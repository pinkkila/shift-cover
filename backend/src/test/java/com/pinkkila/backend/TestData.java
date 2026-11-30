package com.pinkkila.backend;

import com.pinkkila.backend.absence.Absence;
import com.pinkkila.backend.absence.AbsenceType;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRestriction;
import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerPet;
import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitStatus;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Small, valid test data with fictional values. Each test passes only what it is about. The aggregates passed in
 * must already be saved, because the references use their IDs.
 */
public final class TestData {

    public static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    public static final LocalDate SATURDAY = LocalDate.of(2026, 12, 5);
    // Whole seconds: Postgres stores microseconds, so a round trip keeps the value exactly.
    public static final Instant CREATED_AT = Instant.parse("2026-11-30T06:00:00Z");

    private TestData() {
    }

    public static Cleaner cleaner(RestrictionType... restrictions) {
        return cleaner(LocalTime.of(7, 30), LocalTime.of(16, 0), restrictions);
    }

    public static Cleaner cleaner(LocalTime workStart, LocalTime workEnd, RestrictionType... restrictions) {
        return new Cleaner(null, "Testi", "Siivooja", 60.17, 24.94, workStart, workEnd, 450,
                Arrays.stream(restrictions).map(CleanerRestriction::new).collect(Collectors.toSet()));
    }

    public static Cleaner cleanerNamed(String firstName) {
        return new Cleaner(null, firstName, "Siivooja", 60.17, 24.94, LocalTime.of(7, 30), LocalTime.of(16, 0), 450,
                Set.of());
    }

    public static Customer customer(PetType... pets) {
        return customerNamed("Testi", "Asiakas", pets);
    }

    public static Customer customerNamed(String firstName, String lastName, PetType... pets) {
        return new Customer(null, firstName, lastName, "Kuvitteellinen tie 1", "00100", "Helsinki", "040 000 0000",
                60.17, 24.94, KeyHandling.KEY_BOX, "",
                Arrays.stream(pets).map(CustomerPet::new).collect(Collectors.toSet()));
    }

    public static Contract contract(Customer customer, Cleaner regularCleaner) {
        return contract(customer, regularCleaner, MONDAY);
    }

    public static Contract contract(Customer customer, Cleaner regularCleaner, LocalDate firstVisitDate) {
        return new Contract(null, AggregateReference.to(customer.id()), AggregateReference.to(regularCleaner.id()),
                ContractFrequency.BIWEEKLY, firstVisitDate, LocalTime.of(10, 0), 120);
    }

    public static Visit visit(Contract contract, Cleaner cleaner, LocalDate date, LocalTime start, int minutes) {
        return new Visit(null, AggregateReference.to(contract.id()), contract.customerId(),
                AggregateReference.to(cleaner.id()), contract.regularCleanerId(), date, start, minutes,
                VisitStatus.SCHEDULED, null);
    }

    public static Absence absence(Cleaner cleaner, LocalDate startDate, LocalDate endDate) {
        return new Absence(null, AggregateReference.to(cleaner.id()), startDate, endDate, AbsenceType.SICK_LEAVE,
                CREATED_AT);
    }

}
