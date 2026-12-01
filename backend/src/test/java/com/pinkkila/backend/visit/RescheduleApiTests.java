package com.pinkkila.backend.visit;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestData;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.absence.AbsenceRepository;
import com.pinkkila.backend.audit.ChangeEvent;
import com.pinkkila.backend.audit.ChangeEventRepository;
import com.pinkkila.backend.audit.ChangeEventType;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code GET /api/visits/{id}/reschedule-options} and {@code POST /api/visits/{id}/reschedule} through the whole stack,
 * on a hand-made week next to the demo data. Each test runs in a transaction that is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class RescheduleApiTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDate WEDNESDAY = MONDAY.plusDays(2);
    private static final LocalDate THURSDAY = MONDAY.plusDays(3);
    private static final LocalDate FRIDAY = MONDAY.plusDays(4);
    private static final LocalTime TEN = LocalTime.of(10, 0);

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

    private final Map<String, Cleaner> cleaner = new HashMap<>();
    private Contract liisasContract;
    private Visit scheduled;

    /**
     * Tuesday at 16:00. Iida is Liisa Testinen's vakiosiivooja and works 7:30-16:00. Liisa's visit on Wednesday at
     * 10:00-12:00 is scheduled with Iida. Juho is another cleaner.
     */
    @BeforeEach
    void liisasScheduledVisit() {
        clock.set(TUESDAY.atTime(16, 0));
        for (String name : List.of("Iida", "Juho")) {
            cleaner.put(name, cleaners.save(TestData.cleanerNamed(name)));
        }
        liisasContract = contracts.save(TestData.contract(
                customers.save(TestData.customerNamed("Liisa", "Testinen")), cleaner.get("Iida")));
        scheduled = visits.save(visitBy("Iida", WEDNESDAY, TEN, 120));
    }

    // The free times

    /** Wednesday is the next weekday: 7:30 is Iida's first half hour, and the visit doesn't block its own day. */
    @Test
    void theOptionsAreTheVakiosiivoojasFreeTimesFromTheNextWeekday() {
        MvcTestResult result = mvc.get().uri("/api/visits/{id}/reschedule-options?days=1", scheduled.id()).exchange();

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"slots": [{"date": "2026-12-02", "startTime": "07:30"}, {"date": "2026-12-02", "startTime": "12:00"}]}
                """);
    }

    @Test
    void withoutDaysTheSearchGoesOnUntilItHasSix() {
        MvcTestResult result = mvc.get().uri("/api/visits/{id}/reschedule-options", scheduled.id()).exchange();

        assertThat(result).bodyJson().extractingPath("$.slots").asArray().hasSize(6);
    }

    @ParameterizedTest(name = "days={0}: {1}")
    @CsvSource(delimiter = '|', value = {"0 | Min | Vähintään 1 päivä", "29 | Max | Enintään 28 päivää"})
    void daysOutsideOneToTwentyEightIsValidationFailed(int days, String code, String message) {
        MvcTestResult result = mvc.get()
                .uri("/api/visits/{id}/reschedule-options?days={days}", scheduled.id(), days).exchange();

        assertProblem(result, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactly(
                Map.of("field", "days", "code", code, "message", message));
    }

    @Test
    void aCancelledOrPastVisitHasNoOptions() {
        Visit cancelled = visits.save(visitBy("Iida", THURSDAY, TEN, 120).withStatus(VisitStatus.CANCELLED));
        Visit yesterdays = visits.save(visitBy("Iida", MONDAY, TEN, 120));

        assertViolations(options(cancelled), Map.of("code", "VISIT_CANCELLED",
                "message", "Peruttua käyntiä ei voi muuttaa"));
        assertViolations(options(yesterdays), Map.of("code", "DATE_IN_PAST",
                "message", "Mennyttä päivää ei voi muuttaa"));
    }

    // Moving a visit

    @Test
    void movingAScheduledVisitWritesItAndItsChangeEventTogether(CapturedOutput output) {
        MvcTestResult result = reschedule(scheduled, THURSDAY, "09:00", 0);

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"id": %d, "version": 1, "date": "2026-12-03", "startTime": "09:00", "status": "SCHEDULED",
                 "assignedCleaner": {"id": %d, "firstName": "Iida"},
                 "customerMessage": {"firstName": "Liisa", "phone": "040 000 0000",
                     "text": "Hei Liisa! Käyntisi on siirretty: to 3.12. klo 9.00."}}
                """.formatted(scheduled.id(), id("Iida")));
        Visit saved = reload(scheduled);
        assertThat(saved.visitDate()).isEqualTo(THURSDAY);
        assertThat(saved.startTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(saved.assignedCleanerId().getId()).isEqualTo(id("Iida"));
        assertThat(saved.status()).isEqualTo(VisitStatus.SCHEDULED);
        assertThat(eventsOf(scheduled)).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ChangeEventType.VISIT_RESCHEDULED);
            assertThat(event.absenceId()).isNull();
            assertThat(event.actor()).isEqualTo("Työnjohtaja (demo)");
            assertThat(event.summary()).isEqualTo("Testinen ke 2.12. klo 10.00: siirretty to 3.12. klo 9.00.");
            assertThat(event.createdAt()).isEqualTo(clock.instant());
        });
        // IDs only, never a name.
        assertThat(output.getOut().lines().filter(line -> line.contains("visit.rescheduled")))
                .singleElement().asString()
                .endsWith("visit.rescheduled visitId=%d cleanerId=%d".formatted(scheduled.id(), id("Iida")));
    }

    /** Iida is away today, so her visit is open; on Wednesday she is back, after her 10:00-12:00 visit. */
    @Test
    void anOpenVisitGoesBackToItsVakiosiivoojaWithTheAbsenceMessage() {
        absences.save(TestData.absence(cleaner.get("Iida"), TUESDAY, TUESDAY));
        Visit open = visits.save(visitBy("Iida", TUESDAY, TEN, 120).withStatus(VisitStatus.NEEDS_REASSIGNMENT));

        MvcTestResult result = reschedule(open, WEDNESDAY, "13:00", 0);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("SCHEDULED");
        assertThat(result).bodyJson().extractingPath("$.customerMessage.text").isEqualTo(
                "Hei Liisa! Vakiosiivoojasi on estynyt ti 1.12., joten siirsimme käyntisi: ke 2.12. klo 13.00. "
                        + "Pahoittelemme muutosta. Jos aika ei sovi, vastaa tähän viestiin.");
        assertThat(reload(open).assignedCleanerId().getId()).isEqualTo(id("Iida"));
    }

    @Test
    void aVisitWithATuuraajaGoesBackToItsVakiosiivoojaToo() {
        Visit byJuho = visits.save(visitBy("Juho", THURSDAY, TEN, 120));

        MvcTestResult result = reschedule(byJuho, FRIDAY, "10:00", 0);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.assignedCleaner.firstName").isEqualTo("Iida");
        assertThat(result).bodyJson().extractingPath("$.customerMessage.text")
                .isEqualTo("Hei Liisa! Käyntisi on siirretty: pe 4.12. klo 10.00.");
        assertThat(reload(byJuho).hasSubstitute()).isFalse();
    }

    // 409: the supervisor's screen is stale

    @Test
    void aStaleVersionIsAConflictAndChangesNothing() {
        assertProblem(reschedule(scheduled, THURSDAY, "09:00", 3), HttpStatus.CONFLICT, "VERSION_CONFLICT");
        assertNothingChanged();
    }

    @Test
    void theVersionSeenBeforeAnAbsenceLeftTheVisitOpenIsStale() {
        // A dialog shows Liisa's Wednesday visit, version 0. Then Iida's absence is reported, which saves it again.
        assertThat(mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON).content("""
                {"cleanerId": %d, "startDate": "2026-12-02", "endDate": "2026-12-02", "type": "SICK_LEAVE"}
                """.formatted(id("Iida"))).exchange()).hasStatus(HttpStatus.CREATED);

        assertProblem(reschedule(scheduled, THURSDAY, "09:00", 0), HttpStatus.CONFLICT, "VERSION_CONFLICT");
        assertThat(reschedule(scheduled, THURSDAY, "09:00", 1)).hasStatusOk();
    }

    // 422: the checks and the vakiosiivooja's rules

    @ParameterizedTest(name = "{0} {1}: {2}")
    @CsvSource(delimiter = '|', value = {
            "2026-11-30 | 10:00 | DATE_IN_PAST          | Mennyttä päivää ei voi muuttaa",
            "2026-12-02 | 10:00 | SAME_TIME             | Käynti on jo tähän aikaan",
            "2026-12-05 | 10:00 | OUTSIDE_WORKING_HOURS | Työajan ulkopuolella",
            "2026-12-03 | 15:00 | OUTSIDE_WORKING_HOURS | Työajan ulkopuolella"})
    void aTimeTheVisitCantMoveToIsRefusedWithWhyAndNothingChanges(LocalDate date, String start, String code,
                                                                 String message) {
        assertViolations(reschedule(scheduled, date, start, 0), Map.of("code", code, "message", message));
        assertNothingChanged();
    }

    @Test
    void theVakiosiivoojaMustBeAtWork() {
        absences.save(TestData.absence(cleaner.get("Iida"), THURSDAY, THURSDAY));

        assertViolations(reschedule(scheduled, THURSDAY, "09:00", 0), Map.of("code", "CLEANER_ABSENT",
                "message", "Poissa"));
        assertNothingChanged();
    }

    @Test
    void theVakiosiivoojaMustBeFreeWithTheTravelAndTheBreak() {
        visits.save(visitBy("Iida", THURSDAY, LocalTime.of(8, 0), 120));

        // 8:00-10:00, then travel and the break: 10:00 is too soon.
        assertViolations(reschedule(scheduled, THURSDAY, "10:00", 0), Map.of("code", "OVERLAP",
                "message", "Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)"));
        assertNothingChanged();
    }

    @Test
    void theChecksAndTheRulesComeInOneAnswerInOrder() {
        Visit cancelled = visits.save(visitBy("Iida", THURSDAY, TEN, 120).withStatus(VisitStatus.CANCELLED));

        assertViolations(reschedule(cancelled, LocalDate.of(2026, 12, 5), "10:00", 0),
                Map.of("code", "VISIT_CANCELLED", "message", "Peruttua käyntiä ei voi muuttaa"),
                Map.of("code", "OUTSIDE_WORKING_HOURS", "message", "Työajan ulkopuolella"));
    }

    // 400 and 404

    @Test
    void aMissingStartTimeIsValidationFailedWithItsFinnishMessage() {
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reschedule", scheduled.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\": \"2026-12-03\", \"version\": 0}")
                .exchange();

        assertProblem(result, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactly(
                Map.of("field", "startTime", "code", "NotNull", "message", "Aloitusaika on pakollinen"));
    }

    /** Times are "HH:mm" in requests too, the same contract as in every answer. */
    @ParameterizedTest
    @ValueSource(strings = {"09:00:00", "9.00", "9:00"})
    void aTimeThatIsntHourColonMinuteIsMalformed(String start) {
        assertProblem(reschedule(scheduled, THURSDAY, start, 0), HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST");
        assertNothingChanged();
    }

    @Test
    void anUnknownVisitIsNotFound() {
        assertProblem(mvc.get().uri("/api/visits/{id}/reschedule-options", Long.MAX_VALUE).exchange(),
                HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertProblem(mvc.post().uri("/api/visits/{id}/reschedule", Long.MAX_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2026-12-03\", \"startTime\": \"09:00\", \"version\": 0}")
                        .exchange(),
                HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    private MvcTestResult options(Visit visit) {
        return mvc.get().uri("/api/visits/{id}/reschedule-options", visit.id()).exchange();
    }

    private MvcTestResult reschedule(Visit visit, LocalDate date, String start, int version) {
        return mvc.post().uri("/api/visits/{id}/reschedule", visit.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\": \"%s\", \"startTime\": \"%s\", \"version\": %d}".formatted(date, start, version))
                .exchange();
    }

    /** A visit at Liisa's (Iida is the vakiosiivooja) done by the named cleaner. */
    private Visit visitBy(String cleanerName, LocalDate date, LocalTime start, int minutes) {
        return TestData.visit(liisasContract, cleaner.get(cleanerName), date, start, minutes);
    }

    private long id(String cleanerName) {
        return Objects.requireNonNull(cleaner.get(cleanerName).id());
    }

    private Visit reload(Visit visit) {
        return visits.findById(Objects.requireNonNull(visit.id())).orElseThrow();
    }

    private List<ChangeEvent> eventsOf(Visit visit) {
        return changeEvents.findAll().stream()
                .filter(event -> event.visitId() != null && Objects.equals(event.visitId().getId(), visit.id()))
                .toList();
    }

    private void assertNothingChanged() {
        assertThat(reload(scheduled)).isEqualTo(scheduled);
        assertThat(eventsOf(scheduled)).isEmpty();
    }

    private static void assertProblem(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo(code);
    }

    @SafeVarargs
    private static void assertViolations(MvcTestResult result, Map<String, String>... violations) {
        assertProblem(result, HttpStatus.UNPROCESSABLE_CONTENT, "RULE_VIOLATION");
        assertThat(result).bodyJson().extractingPath("$.violations").asArray().containsExactly((Object[]) violations);
    }

}
