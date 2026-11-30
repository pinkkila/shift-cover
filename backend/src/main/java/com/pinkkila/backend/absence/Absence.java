package com.pinkkila.backend.absence;

import com.pinkkila.backend.cleaner.Cleaner;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A cleaner's absence, from {@code startDate} to {@code endDate}, both inclusive. Only the type is stored, never
 * a free-text reason.
 */
public record Absence(
        @Id @Nullable Long id,
        AggregateReference<Cleaner, Long> cleanerId,
        LocalDate startDate,
        LocalDate endDate,
        AbsenceType type,
        // From the injected Clock.
        Instant createdAt) {
}
