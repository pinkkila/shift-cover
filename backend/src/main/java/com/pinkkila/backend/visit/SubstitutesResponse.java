package com.pinkkila.backend.visit;

import com.pinkkila.backend.scheduling.CandidateEvaluation;
import com.pinkkila.backend.scheduling.CandidateEvaluation.Blocked;
import com.pinkkila.backend.scheduling.CandidateEvaluation.Eligible;
import com.pinkkila.backend.scheduling.CleanerSummary;

import java.util.ArrayList;
import java.util.List;

/**
 * The answer of {@code GET /api/visits/{id}/substitutes}: the eligible cleaners best first, each with the reasons
 * the supervisor reads, and the blocked ones with why, in the same shape as a 422's {@code violations[]}. The score
 * only ordered the list, so it isn't here.
 */
record SubstitutesResponse(List<EligibleCleaner> eligible, List<BlockedCleaner> blocked) {

    record CleanerName(long id, String firstName) {
    }

    record ReasonText(String code, String text) {
    }

    record BlockerText(String code, String message) {
    }

    record EligibleCleaner(CleanerName cleaner, List<ReasonText> reasons) {
    }

    record BlockedCleaner(CleanerName cleaner, List<BlockerText> blockers) {
    }

    /** Keeps the ranker's order within each list. */
    static SubstitutesResponse from(List<CandidateEvaluation> ranked) {
        List<EligibleCleaner> eligible = new ArrayList<>();
        List<BlockedCleaner> blocked = new ArrayList<>();
        for (CandidateEvaluation evaluation : ranked) {
            switch (evaluation) {
                case Eligible candidate -> eligible.add(new EligibleCleaner(name(candidate.cleaner()),
                        candidate.reasons().stream()
                                .map(reason -> new ReasonText(reason.code().name(), reason.text()))
                                .toList()));
                case Blocked candidate -> blocked.add(new BlockedCleaner(name(candidate.cleaner()),
                        candidate.blockers().stream()
                                .map(blocker -> new BlockerText(blocker.code().name(), blocker.message()))
                                .toList()));
            }
        }
        return new SubstitutesResponse(List.copyOf(eligible), List.copyOf(blocked));
    }

    private static CleanerName name(CleanerSummary cleaner) {
        return new CleanerName(cleaner.id(), cleaner.firstName());
    }

}
