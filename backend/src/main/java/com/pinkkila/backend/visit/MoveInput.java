package com.pinkkila.backend.visit;

import com.pinkkila.backend.scheduling.Candidate;
import com.pinkkila.backend.scheduling.CleanerCalendar;
import com.pinkkila.backend.scheduling.DayVisit;

/**
 * Everything a move needs about one visit: the visit as the rules see it, at its current time; its vakiosiivooja, who
 * has it after the move; and the vakiosiivooja's visits and absences on the days in question. Loaded by
 * {@link ScheduleQuery}.
 */
record MoveInput(DayVisit visit, Candidate regularCleaner, CleanerCalendar calendar) {
}
