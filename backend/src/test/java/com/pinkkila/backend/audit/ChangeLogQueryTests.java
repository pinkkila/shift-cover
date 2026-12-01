package com.pinkkila.backend.audit;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.absence.Absence;
import com.pinkkila.backend.absence.AbsenceRepository;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.shared.ClockConfig;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;

import static com.pinkkila.backend.TestData.MONDAY;
import static com.pinkkila.backend.TestData.absence;
import static com.pinkkila.backend.TestData.cleanerNamed;
import static com.pinkkila.backend.TestData.contract;
import static com.pinkkila.backend.TestData.customer;
import static com.pinkkila.backend.TestData.visit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJdbcTest
@Import({TestcontainersConfiguration.class, ChangeLogQuery.class})
class ChangeLogQueryTests {

    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDate WEDNESDAY = MONDAY.plusDays(2);
    private static final Instant MORNING = Instant.parse("2026-11-30T06:00:00Z");

    @Autowired
    private ChangeLogQuery changeLogQuery;
    @Autowired
    private ChangeEventRepository changeEvents;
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

    private Visit visit;
    private Absence absence;

    /**
     * The log is the whole table, so each test starts from an empty one; the deletion is rolled back with the test.
     * Iida has a visit on Monday and an absence from Tuesday to Wednesday.
     */
    @BeforeEach
    void iidasVisitAndAbsence() {
        changeEvents.deleteAll();
        Cleaner iida = cleaners.save(cleanerNamed("Iida"));
        visit = visits.save(visit(contracts.save(contract(customers.save(customer()), iida)), iida, MONDAY,
                LocalTime.of(10, 0), 120));
        absence = absences.save(absence(iida, TUESDAY, WEDNESDAY));
    }

    @Test
    void theNewestComeFirstAndTiesGoByTheLaterOne() {
        ChangeEvent first = save(visit, null, MORNING, "Ensimmäinen");
        ChangeEvent second = save(null, absence, MORNING.plus(1, ChronoUnit.HOURS), "Toinen");
        ChangeEvent sameTime = save(visit, null, MORNING.plus(1, ChronoUnit.HOURS), "Kolmas");

        assertThat(changeLogQuery.newest(ClockConfig.ZONE)).extracting(ChangeLog.Entry::id)
                .containsExactly(sameTime.id(), second.id(), first.id());
    }

    /** "Näytä päivä" opens the day where the visit is now, so a later move takes the link with it. */
    @Test
    void theBoardDateIsTheVisitsCurrentDateOrTheAbsencesFirstDay() {
        save(visit, null, MORNING, "Käynti");
        save(null, absence, MORNING.plus(1, ChronoUnit.MINUTES), "Poissaolo");
        visits.save(visit.rescheduledTo(WEDNESDAY, LocalTime.of(9, 0)));

        assertThat(changeLogQuery.newest(ClockConfig.ZONE))
                .extracting(ChangeLog.Entry::summary, ChangeLog.Entry::boardDate)
                .containsExactly(tuple("Poissaolo", TUESDAY), tuple("Käynti", WEDNESDAY));
    }

    /** 22.30 UTC on a winter evening is already half past midnight the next day in Helsinki. */
    @Test
    void theTimesAreHelsinkiWallClockValues() {
        save(visit, null, Instant.parse("2026-11-30T22:30:00Z"), "Käynti");

        assertThat(changeLogQuery.newest(ClockConfig.ZONE)).singleElement().satisfies(entry -> {
            assertThat(entry.createdDate()).isEqualTo(LocalDate.of(2026, 12, 1));
            assertThat(entry.createdTime()).isEqualTo(LocalTime.of(0, 30));
        });
    }

    @Test
    void onlyTheHundredNewestAreListed() {
        List<ChangeEvent> saved = IntStream.range(0, 101)
                .mapToObj(minute -> save(visit, null, MORNING.plus(minute, ChronoUnit.MINUTES), "Muutos " + minute))
                .toList();

        List<ChangeLog.Entry> newest = changeLogQuery.newest(ClockConfig.ZONE);

        assertThat(newest).hasSize(100);
        assertThat(newest.getFirst().id()).isEqualTo(saved.getLast().id());
        assertThat(newest).extracting(ChangeLog.Entry::id).doesNotContain(saved.getFirst().id());
    }

    private ChangeEvent save(@Nullable Visit visit, @Nullable Absence absence, Instant createdAt, String summary) {
        return changeEvents.save(new ChangeEvent(null,
                visit == null ? null : AggregateReference.to(visit.id()),
                absence == null ? null : AggregateReference.to(absence.id()),
                visit == null ? ChangeEventType.ABSENCE_REPORTED : ChangeEventType.VISIT_RESCHEDULED,
                ChangeEvent.DEMO_ACTOR, summary, createdAt));
    }

}
