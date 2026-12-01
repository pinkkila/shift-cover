package com.pinkkila.backend.scheduling;

/** A visit on the day being planned, with its ID, so the visit being filled can be left out. */
public record DayVisit(long id, PlannedVisit planned) {
}
