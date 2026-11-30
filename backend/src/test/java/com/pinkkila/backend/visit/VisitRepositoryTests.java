package com.pinkkila.backend.visit;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.LocalTime;

import static com.pinkkila.backend.ConstraintAssertions.CHECK_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.EXCLUSION_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.assertViolates;
import static com.pinkkila.backend.TestData.MONDAY;
import static com.pinkkila.backend.TestData.SATURDAY;
import static com.pinkkila.backend.TestData.cleaner;
import static com.pinkkila.backend.TestData.contract;
import static com.pinkkila.backend.TestData.customer;
import static com.pinkkila.backend.TestData.visit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJdbcTest
@Import(TestcontainersConfiguration.class)
class VisitRepositoryTests {

    private static final LocalTime TEN = LocalTime.of(10, 0);

    @Autowired
    private VisitRepository visits;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private ContractRepository contracts;

    private Cleaner cleaner;
    private Cleaner otherCleaner;
    private Contract contract;

    @BeforeEach
    void saveTheReferencedAggregates() {
        cleaner = cleaners.save(cleaner());
        otherCleaner = cleaners.save(cleaner());
        contract = contracts.save(contract(customers.save(customer()), cleaner));
    }

    @Test
    void aVisitRoundTripsAndItsFirstVersionIsZero() {
        Visit saved = visits.save(visit(contract, cleaner, MONDAY, TEN, 120));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.version()).isZero();
        assertThat(visits.findById(saved.id())).contains(saved);
    }

    @Test
    void savingAStaleCopyFailsWithOptimisticLocking() {
        Visit original = visits.save(visit(contract, cleaner, MONDAY, TEN, 120));
        Visit updated = visits.save(original.withStatus(VisitStatus.NEEDS_REASSIGNMENT));
        assertThat(updated.version()).isEqualTo(1);

        assertThatThrownBy(() -> visits.save(original.withStatus(VisitStatus.CANCELLED)))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 480})
    void aDurationFrom30To480MinutesIsAllowed(int minutes) {
        visits.save(visit(contract, cleaner, MONDAY, LocalTime.of(7, 0), minutes));
    }

    @ParameterizedTest
    @ValueSource(ints = {29, 481})
    void aDurationOutside30To480MinutesIsRejected(int minutes) {
        assertViolates(CHECK_VIOLATION, "visit_duration_minutes_check",
                () -> visits.save(visit(contract, cleaner, MONDAY, LocalTime.of(7, 0), minutes)));
    }

    @Test
    void aWeekendVisitIsRejected() {
        assertViolates(CHECK_VIOLATION, "visit_visit_date_check",
                () -> visits.save(visit(contract, cleaner, SATURDAY, TEN, 120)));
    }

    @Test
    void anOverlappingVisitForTheSameCleanerIsRejected() {
        visits.save(visit(contract, cleaner, MONDAY, TEN, 120));

        assertViolates(EXCLUSION_VIOLATION, "ex_visit_cleaner_overlap",
                () -> visits.save(visit(contract, cleaner, MONDAY, LocalTime.of(11, 59), 60)));
    }

    @Test
    void backToBackVisitsAreAllowed() {
        visits.save(visit(contract, cleaner, MONDAY, TEN, 120));

        visits.save(visit(contract, cleaner, MONDAY, LocalTime.of(12, 0), 60));
    }

    @Test
    void anOverlappingVisitForAnotherCleanerIsAllowed() {
        visits.save(visit(contract, cleaner, MONDAY, TEN, 120));

        visits.save(visit(contract, otherCleaner, MONDAY, TEN, 120));
    }

    @Test
    void aCancelledVisitBlocksNothing() {
        visits.save(visit(contract, cleaner, MONDAY, TEN, 120).withStatus(VisitStatus.CANCELLED));

        visits.save(visit(contract, cleaner, MONDAY, TEN, 120));
    }

}
