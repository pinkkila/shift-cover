package com.pinkkila.backend.scheduling;

/**
 * The visit that needs a tuuraaja: open, or with a tuuraaja who is being changed. The IDs keep the visit out of
 * every cleaner's day and its own cleaners out of the candidates.
 */
public record VisitToFill(long id, long assignedCleanerId, long regularCleanerId, PlannedVisit planned) {
}
