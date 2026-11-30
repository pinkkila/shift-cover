package com.pinkkila.backend.dayboard;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.visit.VisitStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * The response of {@code GET /api/day}: every cleaner and their visits on one date, in board order. Only what the
 * board shows: whether a cleaner is absent, never the absence type, so the type can't leak.
 */
public record DayBoard(LocalDate date, List<BoardCleaner> cleaners) {

    public record BoardCleaner(long id, String firstName, boolean absent, List<BoardVisit> visits) {
    }

    /** {@code substitute}: the assigned cleaner isn't the regular one ("Tuuraaja" on the board). */
    public record BoardVisit(
            long id,
            @JsonFormat(pattern = "HH:mm") LocalTime startTime,
            @JsonFormat(pattern = "HH:mm") LocalTime endTime,
            VisitStatus status,
            boolean substitute,
            BoardCustomer customer) {
    }

    public record BoardCustomer(String firstName, String lastName, List<PetType> pets) {
    }

}
