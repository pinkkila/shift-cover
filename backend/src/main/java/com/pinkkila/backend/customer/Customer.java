package com.pinkkila.backend.customer;

import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.MappedCollection;

import java.util.Set;

/** A customer with a fictional address and an obviously fake phone number, and the pets in the home. */
public record Customer(
        @Id @Nullable Long id,
        String firstName,
        String lastName,
        String streetAddress,
        String postalCode,
        String city,
        String phone,
        double lat,
        double lon,
        KeyHandling keyHandling,
        // An empty string when there are none.
        String notes,
        @MappedCollection(idColumn = "customer_id") Set<CustomerPet> pets) {

    public Customer {
        // An immutable copy, so the record really is immutable.
        pets = Set.copyOf(pets);
    }

}
