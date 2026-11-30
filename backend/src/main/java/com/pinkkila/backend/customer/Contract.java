package com.pinkkila.backend.customer;

import com.pinkkila.backend.cleaner.Cleaner;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * The customer's recurring cleaning agreement. {@code firstVisitDate} sets the weekday and, for
 * {@code BIWEEKLY}, which weeks the visits fall on.
 */
public record Contract(
        @Id @Nullable Long id,
        AggregateReference<Customer, Long> customerId,
        AggregateReference<Cleaner, Long> regularCleanerId,
        ContractFrequency frequency,
        LocalDate firstVisitDate,
        LocalTime startTime,
        int durationMinutes) {
}
