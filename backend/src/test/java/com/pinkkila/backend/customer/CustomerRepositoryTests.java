package com.pinkkila.backend.customer;

import com.pinkkila.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import static com.pinkkila.backend.TestData.customer;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import(TestcontainersConfiguration.class)
class CustomerRepositoryTests {

    @Autowired
    private CustomerRepository customers;

    @Test
    void aCustomerRoundTripsWithThePets() {
        Customer saved = customers.save(customer(PetType.DOG, PetType.CAT));

        Customer loaded = customers.findById(saved.id()).orElseThrow();

        assertThat(loaded).isEqualTo(saved);
        assertThat(loaded.pets()).extracting(CustomerPet::type).containsExactlyInAnyOrder(PetType.DOG, PetType.CAT);
    }

}
