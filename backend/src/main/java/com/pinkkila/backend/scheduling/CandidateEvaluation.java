package com.pinkkila.backend.scheduling;

import java.util.List;

/**
 * What the ranker says about one cleaner: free to take the visit, or not, and why. The blocked ones are returned
 * too, so the supervisor can see why someone isn't an option.
 */
public sealed interface CandidateEvaluation permits CandidateEvaluation.Eligible, CandidateEvaluation.Blocked {

    CleanerSummary cleaner();

    /** The score only orders the list; the supervisor sees the reasons. */
    record Eligible(CleanerSummary cleaner, int score, List<Reason> reasons) implements CandidateEvaluation {
    }

    /** The blockers are the violations of {@link ScheduleRules}: what a reassign to this cleaner would get. */
    record Blocked(CleanerSummary cleaner, List<Violation> blockers) implements CandidateEvaluation {
    }

}
