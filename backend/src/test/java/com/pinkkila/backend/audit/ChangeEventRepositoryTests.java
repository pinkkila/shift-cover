package com.pinkkila.backend.audit;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.LocalTime;

import static com.pinkkila.backend.ConstraintAssertions.CHECK_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.assertViolates;
import static com.pinkkila.backend.TestData.CREATED_AT;
import static com.pinkkila.backend.TestData.MONDAY;
import static com.pinkkila.backend.TestData.cleaner;
import static com.pinkkila.backend.TestData.contract;
import static com.pinkkila.backend.TestData.customer;
import static com.pinkkila.backend.TestData.visit;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import(TestcontainersConfiguration.class)
class ChangeEventRepositoryTests {

    private static final String ACTOR = "Työnjohtaja (demo)";

    @Autowired
    private ChangeEventRepository changeEvents;
    @Autowired
    private VisitRepository visits;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private ContractRepository contracts;

    @Test
    void aChangeEventForAVisitRoundTrips() {
        Cleaner cleaner = cleaners.save(cleaner());
        Visit visit = visits.save(visit(contracts.save(contract(customers.save(customer()), cleaner)), cleaner,
                MONDAY, LocalTime.of(10, 0), 120));
        ChangeEvent saved = changeEvents.save(new ChangeEvent(null, AggregateReference.to(visit.id()), null,
                ChangeEventType.VISIT_CANCELLED, ACTOR, "Käynti peruttu", CREATED_AT));

        assertThat(changeEvents.findById(saved.id())).contains(saved);
    }

    @Test
    void aChangeEventWithNeitherAVisitNorAnAbsenceIsRejected() {
        assertViolates(CHECK_VIOLATION, "ck_change_event_target",
                () -> changeEvents.save(new ChangeEvent(null, null, null, ChangeEventType.VISIT_CANCELLED, ACTOR,
                        "Käynti peruttu", CREATED_AT)));
    }

}
