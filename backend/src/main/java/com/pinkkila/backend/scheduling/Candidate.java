package com.pinkkila.backend.scheduling;

/** A cleaner the ranker may suggest, with what the rules need to know about them. */
public record Candidate(CleanerSummary cleaner, CleanerProfile profile) {
}
