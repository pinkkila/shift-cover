package com.pinkkila.backend.audit;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * The response of {@code GET /api/events}: Muutosloki, the newest changes first. The times are wall-clock values in
 * the Clock's zone (Europe/Helsinki), so the frontend formats them like every other date and never parses an instant.
 */
public record ChangeLog(List<Entry> events) {

    /** @param boardDate the day "Näytä päivä" opens: the visit's current date, or the absence's first day */
    public record Entry(
            long id,
            LocalDate createdDate,
            @JsonFormat(pattern = "HH:mm") LocalTime createdTime,
            String summary,
            LocalDate boardDate) {
    }

}
