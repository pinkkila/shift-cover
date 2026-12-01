package com.pinkkila.backend.visit;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * The body of {@code POST /api/visits/{id}/reschedule}: the new date and start time ("HH:mm", the same contract as
 * every time in the API), and the version of the visit the supervisor saw, so a stale screen gets a 409.
 */
record RescheduleRequest(
        @NotNull(message = "Päivämäärä on pakollinen") LocalDate date,
        @NotNull(message = "Aloitusaika on pakollinen") @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @NotNull(message = "Versio on pakollinen") @PositiveOrZero(message = "Virheellinen versio") Integer version) {
}
