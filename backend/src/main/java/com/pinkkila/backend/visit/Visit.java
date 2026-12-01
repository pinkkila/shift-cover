package com.pinkkila.backend.visit;

import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.Customer;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * One cleaning visit, created from a contract. The table's generated {@code period} column isn't mapped, so Spring
 * Data JDBC never tries to write it.
 */
public record Visit(
        @Id @Nullable Long id,
        AggregateReference<Contract, Long> contractId,
        AggregateReference<Customer, Long> customerId,
        AggregateReference<Cleaner, Long> assignedCleanerId,
        AggregateReference<Cleaner, Long> regularCleanerId,
        LocalDate visitDate,
        LocalTime startTime,
        int durationMinutes,
        VisitStatus status,
        // Optimistic locking: null until the first save, which stores 0. Every save increments it.
        @Version @Nullable Integer version) {

    /** The assigned cleaner isn't the regular one: the visit has a tuuraaja ("Tuuraaja" on the board). */
    public boolean hasSubstitute() {
        return !Objects.equals(assignedCleanerId.getId(), regularCleanerId.getId());
    }

    public Visit withAssignedCleaner(AggregateReference<Cleaner, Long> cleanerId) {
        return new Visit(id, contractId, customerId, cleanerId, regularCleanerId, visitDate, startTime,
                durationMinutes, status, version);
    }

    /** The visit at a new date and time, back on its vakiosiivooja: a move always restores the vakiosiivooja. */
    public Visit rescheduledTo(LocalDate newDate, LocalTime newStart) {
        return new Visit(id, contractId, customerId, regularCleanerId, regularCleanerId, newDate, newStart,
                durationMinutes, VisitStatus.SCHEDULED, version);
    }

    public Visit withStatus(VisitStatus newStatus) {
        return new Visit(id, contractId, customerId, assignedCleanerId, regularCleanerId, visitDate, startTime,
                durationMinutes, newStatus, version);
    }

}
