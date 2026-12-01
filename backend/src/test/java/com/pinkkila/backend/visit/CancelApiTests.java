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
 * {@code POST /api/visits/{id}/cancel} through the whole stack, on a hand-made day next to the demo data. Each test
 * runs in a transaction that is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class CancelApiTests {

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
     * Tuesday at 16:00. Iida, Liisa Testinen's vakiosiivooja, is away today, so Liisa's visit at 10:00-12:00 is open.
     * Juho is another cleaner, free all week.
     */
    @BeforeEach
    void liisasOpenVisit() {
        clock.set(TUESDAY.atTime(16, 0));
        for (String name : List.of("Iida", "Juho")) {
            cleaner.put(name, cleaners.save(TestData.cleanerNamed(name)));
        }
        liisasContract = contracts.save(TestData.contract(
                customers.save(TestData.customerNamed("Liisa", "Testinen")), cleaner.get("Iida")));
        absences.save(TestData.absence(cleaner.get("Iida"), TUESDAY, TUESDAY));
        open = visits.save(visitBy("Iida", TUESDAY, TEN, 120).withStatus(VisitStatus.NEEDS_REASSIGNMENT));
    }

    @Test
    void cancellingAnOpenVisitWritesItAndItsChangeEventTogether(CapturedOutput output) {
        MvcTestResult result = cancel(open, 0);

        // The visit stays on its cleaner's row, faded with "Peruttu", so the board matches the change log.
        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"id": %d, "version": 1, "date": "2026-12-01", "startTime": "10:00", "status": "CANCELLED",
                 "assignedCleaner": {"id": %d, "firstName": "Iida"},
                 "customerMessage": {"firstName": "Liisa", "phone": "040 000 0000",
                     "text": "Hei Liisa! Käyntisi ti 1.12. klo 10.00 on valitettavasti peruttu. Pahoittelemme. \
                Jos haluat sopia uuden ajan, vastaa tähän viestiin."}}
                """.formatted(open.id(), id("Iida")));
        Visit saved = reload(open);
        assertThat(saved.status()).isEqualTo(VisitStatus.CANCELLED);
        assertThat(saved.assignedCleanerId().getId()).isEqualTo(id("Iida"));
        assertThat(saved.version()).isEqualTo(1);
        assertThat(eventsOf(open)).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ChangeEventType.VISIT_CANCELLED);
            assertThat(event.absenceId()).isNull();
            assertThat(event.actor()).isEqualTo("Työnjohtaja (demo)");
            assertThat(event.summary()).isEqualTo("Testinen ti 1.12. klo 10.00: peruttu.");
            assertThat(event.createdAt()).isEqualTo(clock.instant());
        });
        // IDs only, never a name.
        assertThat(output.getOut().lines().filter(line -> line.contains("visit.cancelled")))
                .singleElement().asString()
                .endsWith("visit.cancelled visitId=%d".formatted(open.id()));
    }

    /** "Valitettavasti peruttu" fits only a cancellation by the company, when nobody can take the visit. */
    @Test
    void aScheduledVisitCantBeCancelled() {
        Visit scheduled = visits.save(visitBy("Iida", WEDNESDAY, TEN, 120));

        assertViolations(cancel(scheduled, 0),
                Map.of("code", "VISIT_NOT_OPEN", "message", "Vain avoimen käynnin voi perua"));
        assertThat(reload(scheduled)).isEqualTo(scheduled);
        assertThat(eventsOf(scheduled)).isEmpty();
    }

    @Test
    void aCancelledVisitCantBeCancelledAgainReassignedOrMoved() {
        assertThat(cancel(open, 0)).hasStatusOk();
        Map<String, String> cancelled = Map.of("code", "VISIT_CANCELLED", "message", "Peruttua käyntiä ei voi muuttaa");

        assertViolations(cancel(open, 1), cancelled);
        assertViolations(mvc.post().uri("/api/visits/{id}/reassign", open.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": 1}".formatted(id("Juho")))
                .exchange(), cancelled);
        assertViolations(mvc.post().uri("/api/visits/{id}/reschedule", open.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\": \"2026-12-02\", \"startTime\": \"13:00\", \"version\": 1}")
                .exchange(), cancelled);
        assertThat(eventsOf(open)).hasSize(1);
    }

    @Test
    void yesterdaysOpenVisitCantBeCancelled() {
        Visit yesterdays = visits.save(visitBy("Iida", MONDAY, TEN, 120)
                .withStatus(VisitStatus.NEEDS_REASSIGNMENT));

        assertViolations(cancel(yesterdays, 0),
                Map.of("code", "DATE_IN_PAST", "message", "Mennyttä päivää ei voi muuttaa"));
    }

    @Test
    void aStaleVersionIsAConflictAndChangesNothing() {
        assertProblem(cancel(open, 3), HttpStatus.CONFLICT, "VERSION_CONFLICT");
        assertThat(reload(open)).isEqualTo(open);
        assertThat(eventsOf(open)).isEmpty();
    }

    @Test
    void aMissingVersionIsValidationFailedWithItsFinnishMessage() {
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/cancel", open.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();

        assertProblem(result, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().containsExactly(
                Map.of("field", "version", "code", "NotNull", "message", "Versio on pakollinen"));
    }

    @Test
    void anUnknownVisitIsNotFound() {
        assertProblem(mvc.post().uri("/api/visits/{id}/cancel", Long.MAX_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\": 0}")
                        .exchange(),
                HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    private MvcTestResult cancel(Visit visit, int version) {
        return mvc.post().uri("/api/visits/{id}/cancel", visit.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": %d}".formatted(version))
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
