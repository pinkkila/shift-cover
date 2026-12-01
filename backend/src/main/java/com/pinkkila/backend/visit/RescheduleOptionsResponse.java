package com.pinkkila.backend.visit;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.pinkkila.backend.scheduling.SlotFinder.Slot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * The answer of {@code GET /api/visits/{id}/reschedule-options}: free times for the visit's vakiosiivooja, in time
 * order. An object rather than a bare array, so a field can be added later without breaking the frontend's schema.
 */
record RescheduleOptionsResponse(List<FreeTime> slots) {

    record FreeTime(LocalDate date, @JsonFormat(pattern = "HH:mm") LocalTime startTime) {
    }

    static RescheduleOptionsResponse from(List<Slot> slots) {
        return new RescheduleOptionsResponse(
                slots.stream().map(slot -> new FreeTime(slot.date(), slot.start())).toList());
    }

}
