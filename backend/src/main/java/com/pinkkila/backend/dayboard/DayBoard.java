package com.pinkkila.backend.dayboard;

import java.time.LocalDate;
import java.util.List;

/**
 * The response of {@code GET /api/day}: every cleaner and their visits on one date, in board order. Only what the
 * board and the visit dialog show: whether a cleaner is absent, never the absence type, so the type can't leak.
 *
 * @param past the date is before today, so the visit dialog only shows information. The server decides, so the
 *             frontend never works out "today" from the device clock.
 */
public record DayBoard(LocalDate date, boolean past, List<BoardCleaner> cleaners) {

    public record BoardCleaner(long id, String firstName, boolean absent, List<VisitView> visits) {
    }

}
