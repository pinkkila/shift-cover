package com.pinkkila.backend.visit;

import com.pinkkila.backend.scheduling.Candidate;
import com.pinkkila.backend.scheduling.DayContext;
import com.pinkkila.backend.scheduling.VisitToFill;

import java.util.List;

/**
 * Everything the ranker and the rules need about one visit: the visit as the rules see it, every cleaner, and the
 * visit's day. Loaded by {@link ScheduleQuery}.
 */
record ScheduleInput(VisitToFill visit, List<Candidate> cleaners, DayContext day) {
}
