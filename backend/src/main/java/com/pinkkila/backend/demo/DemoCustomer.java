package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.scheduling.GeoPoint;

import java.util.Set;

/** A fictional customer in the generated data, linked by its key until the database assigns an ID. */
record DemoCustomer(
        int key,
        String firstName,
        String lastName,
        String streetAddress,
        PostalArea postalArea,
        String phone,
        GeoPoint location,
        KeyHandling keyHandling,
        String notes,
        Set<PetType> pets) {
}
