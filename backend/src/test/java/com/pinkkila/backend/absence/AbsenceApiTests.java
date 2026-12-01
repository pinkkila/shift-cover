package com.pinkkila.backend.absence;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestData;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.audit.ChangeEvent;
import com.pinkkila.backend.audit.ChangeEventRepository;
import com.pinkkila.backend.audit.ChangeEventType;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import com.pinkkila.backend.visit.VisitStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code POST /api/absences} through the whole stack. Each test runs in a transaction that is rolled back, so the
 * hand-made cleaner Iida and her week never mix with the demo data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class AbsenceApiTests {

    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 1);
    private static final LocalDate WEDNESDAY = TUESDAY.plusDays(1);
    private static final LocalDate THURSDAY = TUESDAY.plusDays(2);

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private MutableClock clock;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private VisitRepository visits;
    @Autowired
    private AbsenceRepository absences;
    @Autowired
    private ChangeEventRepository changeEvents;

    private Cleaner iida;
    private Visit tuesday;
    private Visit cancelledTuesday;
    private Visit wednesday;
    private Visit wednesdayAsTuuraaja;
    private Visit thursday;

    /**
     * Tuesday at 16:00, later than every visit that day. Iida's week: her own visits on Tuesday, Wednesday and
     * Thursday, a cancelled one on Tuesday, and on Wednesday she is the tuuraaja on Juho's visit.
     */
    @BeforeEach
    void iidasWeek() {
        clock.set(TUESDAY.atTime(16, 0));
        iida = cleaners.save(TestData.cleanerNamed("Iida"));
        Cleaner juho = cleaners.save(TestData.cleanerNamed("Juho"));
        Customer customer = customers.save(TestData.customer());
        Contract iidasContract = contracts.save(TestData.contract(customer, iida));
        Contract juhosContract = contracts.save(TestData.contract(customer, juho));
        tuesday = visits.save(TestData.visit(iidasContract, iida, TUESDAY, LocalTime.of(9, 0), 120));
        cancelledTuesday = visits.save(TestData.visit(iidasContract, iida, TUESDAY, LocalTime.of(13, 0), 120)
                .withStatus(VisitStatus.CANCELLED));
        wednesday = visits.save(TestData.visit(iidasContract, iida, WEDNESDAY, LocalTime.of(9, 0), 120));
        wednesdayAsTuuraaja = visits.save(TestData.visit(juhosContract, iida, WEDNESDAY, LocalTime.of(12, 0), 120));
        thursday = visits.save(TestData.visit(iidasContract, iida, THURSDAY, LocalTime.of(9, 0), 120));
    }

    @Test
    void aTwoDayAbsenceLeavesTheVisitsOnBothDaysOpenAndWritesTheAbsenceAndOneChangeEvent() {
        MvcTestResult result = report(iida.id(), "2026-12-01", "2026-12-02", "SICK_LEAVE");

        Absence absence = onlyAbsenceOfIida();
        assertThat(result).hasStatus(HttpStatus.CREATED).hasContentType(MediaType.APPLICATION_JSON);
        // Strict: this order, and nothing else in the body, so never the absence type.
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"absenceId": %d, "affectedVisits": [
                    {"id": %d, "date": "2026-12-01", "startTime": "09:00"},
                    {"id": %d, "date": "2026-12-02", "startTime": "09:00"},
                    {"id": %d, "date": "2026-12-02", "startTime": "12:00"}]}
                """.formatted(absence.id(), tuesday.id(), wednesday.id(), wednesdayAsTuuraaja.id()));

        // Open, and saved through the repository, so a screen opened before the absence is now stale.
        for (Visit flagged : List.of(tuesday, wednesday, wednesdayAsTuuraaja)) {
            assertThat(reload(flagged)).satisfies(visit -> {
                assertThat(visit.status()).isEqualTo(VisitStatus.NEEDS_REASSIGNMENT);
                assertThat(visit.version()).isEqualTo(flagged.version() + 1);
            });
        }
        assertThat(reload(cancelledTuesday)).isEqualTo(cancelledTuesday);
        assertThat(reload(thursday)).isEqualTo(thursday);

        assertThat(absence.startDate()).isEqualTo(TUESDAY);
        assertThat(absence.endDate()).isEqualTo(WEDNESDAY);
        assertThat(absence.type()).isEqualTo(AbsenceType.SICK_LEAVE);
        assertThat(absence.createdAt()).isEqualTo(clock.instant());
        assertThat(eventsOf(absence)).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ChangeEventType.ABSENCE_REPORTED);
            assertThat(event.visitId()).isNull();
            assertThat(event.actor()).isEqualTo("Työnjohtaja (demo)");
            assertThat(event.summary()).isEqualTo("Poissaolo: Iida 1.12.–2.12. Avoimiksi merkittiin 3 käyntiä.");
            assertThat(event.createdAt()).isEqualTo(clock.instant());
        });
    }

    /** Only Iida's: other tests may leave open visits of their own in the shared demo data. */
    @Test
    void theOpenVisitsListTheFlaggedVisitsInDateAndTimeOrder() {
        report(iida.id(), "2026-12-01", "2026-12-02", "SICK_LEAVE");

        MvcTestResult result = mvc.get().uri("/api/open-visits").exchange();

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson()
                .extractingPath("$.visits[?(@.assignedCleaner.id == %d)].id".formatted(iida.id())).asArray()
                .extracting(id -> ((Number) id).longValue())
                .containsExactly(tuesday.id(), wednesday.id(), wednesdayAsTuuraaja.id());
    }

    @Test
    void theChangeEventSaysHowManyVisitsWereLeftOpen() {
        report(iida.id(), "2026-12-03", "2026-12-03", "VACATION");
        report(iida.id(), "2026-12-05", "2026-12-06", "OTHER");

        assertThat(absences.findAll().stream().filter(this::isIidas).flatMap(absence -> eventsOf(absence).stream())
                .map(ChangeEvent::summary))
                .containsExactlyInAnyOrder(
                        "Poissaolo: Iida 3.12. Avoimeksi merkittiin 1 käynti.",
                        "Poissaolo: Iida 5.12.–6.12. Ei käyntejä poissaolon aikana.");
    }

    @ParameterizedTest
    @CsvSource({
            "SICK_LEAVE, Sairauspoissaolo",
            "CHILD_CARE_LEAVE, Tilapäinen hoitovapaa",
            "VACATION, Loma",
            "OTHER, Muu poissaolo"})
    void theResponseTheChangeLogAndTheLogNeverNameTheAbsenceType(AbsenceType type, String label,
                                                                 CapturedOutput output) throws Exception {
        MvcTestResult result = report(iida.id(), "2026-12-01", "2026-12-01", type.name());

        assertThat(result).hasStatus(HttpStatus.CREATED);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String summary = eventsOf(onlyAbsenceOfIida()).getFirst().summary();
        for (String text : List.of(body, summary, output.getOut())) {
            assertThat(text).doesNotContain(type.name()).doesNotContain(label);
        }
        // The one business log line holds IDs and counts only.
        assertThat(output.getOut().lines().filter(line -> line.contains("absence.reported")))
                .singleElement().asString()
                .matches(".* INFO \\[[A-Za-z0-9-]+] .*absence\\.reported absenceId=\\d+ cleanerId=\\d+ days=1 "
                        + "affectedVisits=1$");
    }

    // The rejections, in the order the service checks them: the cleaner, the dates, an overlapping absence.

    @Test
    void anUnknownCleanerIsNotFound() {
        MvcTestResult result = report(Long.MAX_VALUE, "2026-12-01", "2026-12-01", "SICK_LEAVE");

        assertProblem(result, HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    @Test
    void aMissingFieldIsValidationFailedWithItsFinnishMessage() {
        MvcTestResult result = mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cleanerId": %d, "startDate": "2026-12-01", "endDate": "2026-12-01"}
                        """.formatted(iida.id()))
                .exchange();

        assertProblem(result, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactly(
                Map.of("field", "type", "code", "NotNull", "message", "Poissaolon tyyppi on pakollinen"));
    }

    @Test
    void anAbsenceThatStartedYesterdayIsInThePastAndChangesNothing() {
        MvcTestResult result = report(iida.id(), "2026-11-30", "2026-12-01", "SICK_LEAVE");

        assertProblem(result, HttpStatus.UNPROCESSABLE_CONTENT, "RULE_VIOLATION");
        assertThat(result).bodyJson().extractingPath("$.violations").asArray().containsExactly(
                Map.of("code", "DATE_IN_PAST", "message", "Mennyttä päivää ei voi muuttaa"));
        assertNothingChanged();
    }

    @Test
    void fifteenDaysIsAnInvalidRange() {
        MvcTestResult result = report(iida.id(), "2026-12-01", "2026-12-15", "VACATION");

        assertProblem(result, HttpStatus.UNPROCESSABLE_CONTENT, "RULE_VIOLATION");
        assertThat(result).bodyJson().extractingPath("$.violations").asArray().containsExactly(
                Map.of("code", "INVALID_ABSENCE_RANGE",
                        "message", "Tarkista poissaolon päivät (enintään 14 päivää)"));
        assertNothingChanged();
    }

    @Test
    void anAbsenceOverlappingOneAlreadyReportedIsAbsenceExistsAndChangesNothing() {
        Absence earlier = absences.save(TestData.absence(iida, WEDNESDAY, WEDNESDAY));

        MvcTestResult result = report(iida.id(), "2026-12-01", "2026-12-02", "SICK_LEAVE");

        assertProblem(result, HttpStatus.CONFLICT, "ABSENCE_EXISTS");
        assertThat(absences.findAll().stream().filter(this::isIidas)).containsExactly(earlier);
        assertThat(reload(tuesday)).isEqualTo(tuesday);
    }

    private MvcTestResult report(long cleanerId, String startDate, String endDate, String type) {
        return mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cleanerId": %d, "startDate": "%s", "endDate": "%s", "type": "%s"}
                        """.formatted(cleanerId, startDate, endDate, type))
                .exchange();
    }

    private static void assertProblem(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo(code);
    }

    private void assertNothingChanged() {
        assertThat(absences.findAll().stream().filter(this::isIidas)).isEmpty();
        assertThat(reload(tuesday)).isEqualTo(tuesday);
    }

    private Absence onlyAbsenceOfIida() {
        List<Absence> iidas = absences.findAll().stream().filter(this::isIidas).toList();
        assertThat(iidas).hasSize(1);
        return iidas.getFirst();
    }

    private boolean isIidas(Absence absence) {
        return Objects.equals(absence.cleanerId().getId(), iida.id());
    }

    private List<ChangeEvent> eventsOf(Absence absence) {
        return changeEvents.findAll().stream()
                .filter(event -> event.absenceId() != null
                        && Objects.equals(event.absenceId().getId(), absence.id()))
                .toList();
    }

    private Visit reload(Visit visit) {
        return visits.findById(Objects.requireNonNull(visit.id())).orElseThrow();
    }

}
