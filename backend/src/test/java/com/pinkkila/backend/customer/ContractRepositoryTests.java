package com.pinkkila.backend.customer;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import static com.pinkkila.backend.ConstraintAssertions.CHECK_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.assertViolates;
import static com.pinkkila.backend.TestData.SATURDAY;
import static com.pinkkila.backend.TestData.cleaner;
import static com.pinkkila.backend.TestData.contract;
import static com.pinkkila.backend.TestData.customer;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import(TestcontainersConfiguration.class)
class ContractRepositoryTests {

    @Autowired
    private ContractRepository contracts;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private CleanerRepository cleaners;

    private Customer customer;
    private Cleaner cleaner;

    @BeforeEach
    void saveTheReferencedAggregates() {
        customer = customers.save(customer());
        cleaner = cleaners.save(cleaner());
    }

    @Test
    void aContractRoundTripsWithItsReferences() {
        Contract saved = contracts.save(contract(customer, cleaner));

        Contract loaded = contracts.findById(saved.id()).orElseThrow();

        assertThat(loaded).isEqualTo(saved);
        assertThat(loaded.customerId().getId()).isEqualTo(customer.id());
        assertThat(loaded.regularCleanerId().getId()).isEqualTo(cleaner.id());
    }

    @Test
    void aFirstVisitOnAWeekendIsRejected() {
        assertViolates(CHECK_VIOLATION, "contract_first_visit_date_check",
                () -> contracts.save(contract(customer, cleaner, SATURDAY)));
    }

}
