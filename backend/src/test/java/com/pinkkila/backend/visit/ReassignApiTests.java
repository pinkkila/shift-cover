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
import com.pinkkila.backend.cleaner.CleanerRestriction;
import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.customer.PetType;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code POST /api/visits/{id}/reassign} through the whole stack, on a hand-made day next to the demo data. Each test
 * runs in a transaction that is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class ReassignApiTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDate WEDNESDAY = MONDAY.plusDays(2);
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
    private Visit open;

    /**
     * Tuesday at 16:00. Liisa Testinen has a dog, and Iida is her vakiosiivooja. Her visit at 10:00-12:00 today is
     * open. Juho and Kalle are free; Leena doesn't take homes with a dog, Minna is absent and Olli is busy at 10:30.
     */
    @BeforeEach
    void liisasOpenVisit() {
        clock.set(TUESDAY.atTime(16, 0));
        for (String name : List.of("Iida", "Juho", "Kalle", "Minna", "Olli")) {
            cleaner.put(name, cleaners.save(TestData.cleanerNamed(name)));
        }
        cleaner.put("Leena", cleaners.save(new Cleaner(null, "Leena", "Siivooja", 60.17, 24.94,
                LocalTime.of(7, 30), LocalTime.of(16, 0), 450,
                Set.of(new CleanerRestriction(RestrictionType.NO_DOGS)))));
        liisasContract = contracts.save(TestData.contract(
                customers.save(TestData.customerNamed("Liisa", "Testinen", PetType.DOG)), cleaner.get("Iida")));
        absences.save(TestData.absence(cleaner.get("Minna"), TUESDAY, TUESDAY));
        visits.save(visitBy("Olli", TUESDAY, LocalTime.of(10, 30), 60));
        open = visits.save(visitBy("Iida", TUESDAY, TEN, 120).withStatus(VisitStatus.NEEDS_REASSIGNMENT));
    }

    @Test
    void reassignMakesTheCleanerTheTuuraajaAndWritesItsChangeEventWithIt(CapturedOutput output) {
        MvcTestResult result = reassign(open, "Juho", 0);

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        // The visit as it is now, and the message for the customer, with whom to send it to.
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"id": %d, "version": 1, "date": "2026-12-01", "startTime": "10:00", "status": "SCHEDULED",
                 "assignedCleaner": {"id": %d, "firstName": "Juho"},
                 "customerMessage": {"firstName": "Liisa", "phone": "040 000 0000",
                     "text": "Hei Liisa! Vakiosiivoojasi on estynyt ti 1.12. Käyntisi klo 10.00 hoitaa tuuraajana Juho."}}
                """.formatted(open.id(), id("Juho")));
        Visit saved = reload(open);
        assertThat(saved.assignedCleanerId().getId()).isEqualTo(id("Juho"));
        assertThat(saved.regularCleanerId().getId()).isEqualTo(id("Iida"));
        assertThat(saved.status()).isEqualTo(VisitStatus.SCHEDULED);
        assertThat(saved.version()).isEqualTo(1);
        assertThat(eventsOf(open)).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ChangeEventType.VISIT_REASSIGNED);
            assertThat(event.absenceId()).isNull();
            assertThat(event.actor()).isEqualTo("Työnjohtaja (demo)");
            assertThat(event.summary()).isEqualTo("Testinen ti 1.12. klo 10.00: tuuraajaksi Juho.");
            assertThat(event.createdAt()).isEqualTo(clock.instant());
        });
        // IDs only, never a name.
        assertThat(output.getOut().lines().filter(line -> line.contains("visit.reassigned")))
                .singleElement().asString()
                .endsWith("visit.reassigned visitId=%d cleanerId=%d".formatted(open.id(), id("Juho")));
    }

    @Test
    void aTuuraajaCanBeChangedAndTheChangeLogSaysWhoHadTheVisitBefore() {
        Visit byJuho = visits.save(visitBy("Juho", WEDNESDAY, TEN, 120));

        MvcTestResult result = reassign(byJuho, "Kalle", 0);

        assertThat(result).hasStatusOk();
        assertThat(eventsOf(byJuho)).singleElement().extracting(ChangeEvent::summary)
                .isEqualTo("Testinen ke 2.12. klo 10.00: tuuraajaksi Kalle (aiemmin Juho).");
    }

    // 409: the supervisor's screen is stale

    @Test
    void aStaleVersionIsAConflictAndChangesNothing() {
        MvcTestResult result = reassign(open, "Juho", 3);

        assertProblem(result, HttpStatus.CONFLICT, "VERSION_CONFLICT");
        assertThat(reload(open)).isEqualTo(open);
        assertThat(eventsOf(open)).isEmpty();
    }

    @Test
    void theVersionSeenBeforeAnAbsenceLeftTheVisitOpenIsStale() {
        // A dialog shows Iida's Wednesday visit, version 0. Then Iida's absence is reported, which saves it again.
        Visit onScreen = visits.save(visitBy("Iida", WEDNESDAY, TEN, 120));
        assertThat(mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON).content("""
                {"cleanerId": %d, "startDate": "2026-12-02", "endDate": "2026-12-02", "type": "SICK_LEAVE"}
                """.formatted(id("Iida"))).exchange()).hasStatus(HttpStatus.CREATED);

        assertProblem(reassign(onScreen, "Juho", 0), HttpStatus.CONFLICT, "VERSION_CONFLICT");
        assertThat(reassign(onScreen, "Juho", 1)).hasStatusOk();
    }

    // 422: the checks and the rules

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(delimiter = '|', value = {
            "Minna | CLEANER_ABSENT | Poissa",
            "Olli  | OVERLAP        | Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)",
            "Leena | PET_RESTRICTION | Ei koirakohteita"})
    void aTargetWhoCantTakeTheVisitIsRefusedWithWhyAndNothingChanges(String name, String code, String message) {
        assertViolations(reassign(open, name, 0), Map.of("code", code, "message", message));
        assertThat(reload(open)).isEqualTo(open);
        assertThat(eventsOf(open)).isEmpty();
    }

    @Test
    void theVakiosiivoojaCantBeChosenAsTheTuuraaja() {
        assertViolations(reassign(open, "Iida", 0), noSubstituteNeeded());
    }

    @Test
    void aVisitWithItsVakiosiivoojaNeedsNoTuuraaja() {
        Visit scheduled = visits.save(visitBy("Iida", WEDNESDAY, TEN, 120));

        assertViolations(reassign(scheduled, "Juho", 0), noSubstituteNeeded());
    }

    @Test
    void theCurrentTuuraajaCantBeChosenAgain() {
        Visit byJuho = visits.save(visitBy("Juho", WEDNESDAY, TEN, 120));

        assertViolations(reassign(byJuho, "Juho", 0),
                Map.of("code", "ALREADY_ASSIGNED", "message", "Siivooja hoitaa jo tämän käynnin"));
    }

    @Test
    void theChecksAndTheRulesComeInOneAnswerInOrder() {
        Visit cancelled = visits.save(visitBy("Iida", WEDNESDAY, TEN, 120).withStatus(VisitStatus.CANCELLED));
        absences.save(TestData.absence(cleaner.get("Kalle"), WEDNESDAY, WEDNESDAY));

        assertViolations(reassign(cancelled, "Kalle", 0),
                Map.of("code", "VISIT_CANCELLED", "message", "Peruttua käyntiä ei voi muuttaa"),
                Map.of("code", "CLEANER_ABSENT", "message", "Poissa"));
    }

    @Test
    void yesterdaysOpenVisitCantBeReassigned() {
        Visit yesterday = visits.save(visitBy("Iida", MONDAY, TEN, 120)
                .withStatus(VisitStatus.NEEDS_REASSIGNMENT));

        assertViolations(reassign(yesterday, "Juho", 0),
                Map.of("code", "DATE_IN_PAST", "message", "Mennyttä päivää ei voi muuttaa"));
    }

    // 400 and 404

    @Test
    void aMissingVersionIsValidationFailedWithItsFinnishMessage() {
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reassign", open.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d}".formatted(id("Juho")))
                .exchange();

        assertProblem(result, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactly(
                Map.of("field", "version", "code", "NotNull", "message", "Versio on pakollinen"));
    }

    @Test
    void anUnknownVisitOrCleanerIsNotFound() {
        MvcTestResult unknownVisit = mvc.post().uri("/api/visits/{id}/reassign", Long.MAX_VALUE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": 0}".formatted(id("Juho")))
                .exchange();
        MvcTestResult unknownCleaner = mvc.post().uri("/api/visits/{id}/reassign", open.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": 0}".formatted(Long.MAX_VALUE))
                .exchange();

        assertProblem(unknownVisit, HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertProblem(unknownCleaner, HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertThat(reload(open)).isEqualTo(open);
    }

    private MvcTestResult reassign(Visit visit, String cleanerName, int version) {
        return mvc.post().uri("/api/visits/{id}/reassign", visit.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": %d}".formatted(id(cleanerName), version))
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

    private static Map<String, String> noSubstituteNeeded() {
        return Map.of("code", "NO_SUBSTITUTE_NEEDED",
                "message", "Käynnillä on vakiosiivooja, eikä tuuraajaa tarvita");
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
