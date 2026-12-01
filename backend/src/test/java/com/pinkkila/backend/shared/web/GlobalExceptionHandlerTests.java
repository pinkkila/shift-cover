package com.pinkkila.backend.shared.web;

import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.scheduling.ViolationCode;
import com.pinkkila.backend.shared.AbsenceAlreadyExistsException;
import com.pinkkila.backend.shared.NotFoundException;
import com.pinkkila.backend.shared.RuleViolationException;
import com.pinkkila.backend.shared.VersionConflictException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Only the fixture controller, plus the advice and RequestIdFilter, which @WebMvcTest includes by default. The
// @Import is needed because Spring Boot's test scanning skips classes nested in a test class.
@WebMvcTest(GlobalExceptionHandlerTests.FixtureController.class)
@Import(GlobalExceptionHandlerTests.FixtureController.class)
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTests {

    private static final Map<ProblemType, String> CONFLICT_DETAILS = Map.of(
            ProblemType.ABSENCE_EXISTS, "Siivoojalle on jo ilmoitettu poissaolo, joka osuu samoille päiville.",
            ProblemType.SCHEDULE_CONFLICT, "Siivoojalle ehdittiin juuri varata toinen käynti samaan aikaan.",
            ProblemType.DATA_CONFLICT, "Tiedot muuttuivat samaan aikaan. Päivitä tiedot ja yritä uudelleen.");

    @Autowired
    private MockMvcTester mvc;

    @Test
    void aValidRequestPasses() {
        MvcTestResult result = mvc.post().uri("/test/fixture/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"date": "2026-12-01", "kind": "REGULAR"}
                        """)
                .exchange();

        assertThat(result).hasStatusOk();
    }

    @Test
    void anInvalidBodyIsValidationFailedWithFieldErrorsButNoRejectedValue() throws Exception {
        MvcTestResult result = mvc.post().uri("/test/fixture/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"kind": "REGULAR", "note": "REJECTED-VALUE-1234"}
                        """)
                .exchange();

        assertProblem(result, ProblemType.VALIDATION_FAILED, "Tarkista lomakkeen tiedot.");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactlyInAnyOrder(
                Map.of("field", "date", "code", "NotNull", "message", "Päivämäärä on pakollinen"),
                Map.of("field", "note", "code", "Size", "message", "Huomautus on liian pitkä"));
        assertThat(body(result)).doesNotContain("REJECTED-VALUE-1234");
    }

    @Test
    void anInvalidParameterIsValidationFailedWithFieldErrors() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/day?date=2026-12-01&days=99").exchange();

        assertProblem(result, ProblemType.VALIDATION_FAILED, "Tarkista lomakkeen tiedot.");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactly(
                Map.of("field", "days", "code", "Max", "message", "Enintään 28 päivää"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"date\": \"2026-12-01\", \"kind\": ",
            "{\"date\": \"2026-12-01\", \"kind\": \"UNKNOWN\"}",
            "{\"date\": \"2026-12-01\", \"kind\": \"REGULAR\", \"unknownField\": 1}"})
    void anUnreadableBodyIsMalformedRequest(String json) throws Exception {
        MvcTestResult result = mvc.post().uri("/test/fixture/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();

        assertProblem(result, ProblemType.MALFORMED_REQUEST, "Pyynnön muoto on virheellinen.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/test/fixture/day?date=abc", "/test/fixture/day"})
    void aWrongOrMissingParameterIsMalformedRequest(String uri) throws Exception {
        MvcTestResult result = mvc.get().uri(uri).exchange();

        assertProblem(result, ProblemType.MALFORMED_REQUEST, "Pyynnön muoto on virheellinen.");
    }

    @Test
    void anUnexpectedExceptionIsAGenericInternalErrorAndOnlyTheLogHasTheDetails(CapturedOutput output)
            throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/failure").exchange();

        String requestId = result.getResponse().getHeader(RequestIdFilter.HEADER);
        assertProblem(result, ProblemType.INTERNAL_ERROR, "Odottamaton virhe. Virhetunnus: " + requestId);
        assertThat(body(result)).doesNotContainIgnoringCase("secret");
        // The ERROR line carries the request ID, and the exception goes to the log with its stack trace.
        assertThat(output)
                .contains("ERROR [" + requestId + "]")
                .contains("request.failed code=INTERNAL_ERROR path=/test/fixture/failure")
                .contains("java.lang.RuntimeException: secret SQL");
    }

    @Test
    void anUnknownPathIsNotFound() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/does-not-exist").exchange();

        assertProblem(result, ProblemType.NOT_FOUND, "Pyydettyä osoitetta ei löytynyt.");
    }

    @Test
    void aWrongMethodIsMethodNotAllowedWithTheAllowedMethods(CapturedOutput output) throws Exception {
        MvcTestResult result = mvc.delete().uri("/test/fixture/visits").exchange();

        assertProblem(result, ProblemType.METHOD_NOT_ALLOWED, "Osoite ei tue tätä HTTP-metodia.");
        assertThat(result).headers().hasSingleValue("Allow", "POST");
        // One DEBUG line from our handler, and no WARN from Spring's base class.
        assertThat(output)
                .contains("request.rejected code=METHOD_NOT_ALLOWED path=/test/fixture/visits")
                .doesNotContain("Request method 'DELETE' is not supported");
    }

    @Test
    void aWrongContentTypeIsUnsupportedMediaType() throws Exception {
        MvcTestResult result = mvc.post().uri("/test/fixture/visits")
                .contentType(MediaType.TEXT_PLAIN)
                .content("date=2026-12-01")
                .exchange();

        assertProblem(result, ProblemType.UNSUPPORTED_MEDIA_TYPE, "Lähetä pyynnön runko JSON-muodossa.");
    }

    // The domain exceptions and the database's refusals

    @Test
    void anUnknownIdIsNotFound() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/missing").exchange();

        assertProblem(result, ProblemType.NOT_FOUND, "Pyydettyä tietoa ei löytynyt. Demo on ehkä nollattu.");
    }

    @Test
    void aRuleViolationListsEachViolationWithItsMessage() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/rule-violation").exchange();

        assertProblem(result, ProblemType.RULE_VIOLATION, "Muutos ei ole mahdollinen. Syyt ovat violations-listassa.");
        assertThat(result).bodyJson().extractingPath("$.violations").asArray().containsExactly(
                Map.of("code", "DATE_IN_PAST", "message", "Mennyttä päivää ei voi muuttaa"),
                Map.of("code", "PET_RESTRICTION", "message", "Ei koirakohteita"));
    }

    @Test
    void anOverlappingAbsenceIsAbsenceExists() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/absence-exists").exchange();

        assertProblem(result, ProblemType.ABSENCE_EXISTS, CONFLICT_DETAILS.get(ProblemType.ABSENCE_EXISTS));
    }

    /** A stale screen, and the same race caught by {@code @Version} between a request's load and save. */
    @ParameterizedTest
    @ValueSource(strings = {"/test/fixture/stale-version", "/test/fixture/optimistic-lock"})
    void aStaleVersionIsVersionConflict(String uri) throws Exception {
        MvcTestResult result = mvc.get().uri(uri).exchange();

        assertProblem(result, ProblemType.VERSION_CONFLICT,
                "Käyntiä muutettiin sillä välin. Päivitä tiedot ja yritä uudelleen.");
        assertThat(body(result)).doesNotContainIgnoringCase("secret");
    }

    /** The exclusion constraints catch what two requests racing past the services' checks would break. */
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "ex_absence_cleaner_overlap, ABSENCE_EXISTS",
            "ex_visit_cleaner_overlap, SCHEDULE_CONFLICT",
            "ck_absence_range, DATA_CONFLICT"})
    void aRefusedWriteIsMappedByTheConstraintsNameWhichNeverReachesTheResponse(String constraint, ProblemType type)
            throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/constraint?name={name}", constraint).exchange();

        assertProblem(result, type, CONFLICT_DETAILS.get(type));
        assertThat(body(result)).doesNotContain(constraint).doesNotContainIgnoringCase("secret");
    }

    @Test
    void anUnexpectedConstraintIsOneWarningWithOnlyTheConstraintsName(CapturedOutput output) throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/constraint?name=ck_absence_range").exchange();

        String requestId = result.getResponse().getHeader(RequestIdFilter.HEADER);
        assertThat(output)
                .contains("WARN [" + requestId + "]")
                .contains("request.conflict code=DATA_CONFLICT constraint=ck_absence_range "
                        + "path=/test/fixture/constraint")
                .doesNotContain("secret")
                .doesNotContain("request.rejected");
    }

    @Test
    void aRefusalWithoutAConstraintNameIsDataConflict() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/fixture/integrity").exchange();

        assertProblem(result, ProblemType.DATA_CONFLICT, CONFLICT_DETAILS.get(ProblemType.DATA_CONFLICT));
    }

    /**
     * Checked for every error: the content type; type, code, status and title from one ProblemType; and our own
     * detail, never the exception's message. code and errorId must be top-level fields (Spring's ProblemDetail
     * mixin flattens the properties under Jackson 3), and nothing in the body may name Java classes or the JSON
     * library.
     */
    private static void assertProblem(MvcTestResult result, ProblemType type, String detail) throws Exception {
        String requestId = result.getResponse().getHeader(RequestIdFilter.HEADER);
        assertThat(requestId).isNotBlank();
        assertThat(result).hasStatus(type.status()).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().isLenientlyEqualTo("""
                {"type": "%s", "title": "%s", "status": %d, "detail": "%s", "code": "%s", "errorId": "%s"}
                """.formatted(type.typeUri(), type.title(), type.status().value(), detail, type.code(), requestId));
        assertThat(body(result))
                .doesNotContainIgnoringCase("java.")
                .doesNotContainIgnoringCase("com.pinkkila")
                .doesNotContainIgnoringCase("exception")
                .doesNotContainIgnoringCase("jackson");
    }

    private static String body(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Stands in for the real controllers, which come in later milestones. */
    @RestController
    @RequestMapping("/test/fixture")
    static class FixtureController {

        enum Kind { REGULAR, EXTRA }

        record FixtureRequest(
                @NotNull(message = "Päivämäärä on pakollinen") LocalDate date,
                @NotNull(message = "Tyyppi on pakollinen") Kind kind,
                @Size(max = 10, message = "Huomautus on liian pitkä") String note) {
        }

        @PostMapping("/visits")
        void create(@Valid @RequestBody FixtureRequest request) {
        }

        @GetMapping("/day")
        String day(@RequestParam LocalDate date,
                   @RequestParam(defaultValue = "1") @Min(value = 1, message = "Vähintään 1 päivä")
                   @Max(value = 28, message = "Enintään 28 päivää") int days) {
            return "ok";
        }

        @GetMapping("/failure")
        String failure() {
            throw new RuntimeException("secret SQL: select * from customer");
        }

        @GetMapping("/missing")
        String missing() {
            throw new NotFoundException("Visit", 41);
        }

        @GetMapping("/rule-violation")
        String ruleViolation() {
            throw new RuleViolationException(List.of(Violation.of(ViolationCode.DATE_IN_PAST),
                    new Violation(ViolationCode.PET_RESTRICTION, "Ei koirakohteita")));
        }

        @GetMapping("/absence-exists")
        String absenceExists() {
            throw new AbsenceAlreadyExistsException(3);
        }

        /** As the database reports an exclusion violation: the constraint's name is a field of its own. */
        @GetMapping("/constraint")
        String constraint(@RequestParam String name) {
            ServerErrorMessage serverError = new ServerErrorMessage(String.join("\u0000",
                    "SERROR", "C23P01", "Mconflicting key value violates exclusion constraint \"" + name + "\"",
                    "n" + name));
            throw new DataIntegrityViolationException("secret SQL: insert into absence",
                    new PSQLException(serverError));
        }

        @GetMapping("/stale-version")
        String staleVersion() {
            throw new VersionConflictException(41);
        }

        @GetMapping("/optimistic-lock")
        String optimisticLock() {
            throw new OptimisticLockingFailureException("secret: update visit set version = 2");
        }

        @GetMapping("/integrity")
        String integrity() {
            throw new DataIntegrityViolationException("secret SQL: insert into absence");
        }

    }

}
