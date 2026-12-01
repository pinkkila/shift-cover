package com.pinkkila.backend.visit;

import com.pinkkila.backend.scheduling.CandidateEvaluation;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.SubstituteRanker;
import com.pinkkila.backend.shared.NotFoundException;
import com.pinkkila.backend.shared.RuleViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** The actions on one visit. Reassign comes next; reschedule and cancel in milestone 3. */
@Service
class VisitService {

    private final VisitRepository visits;
    private final ScheduleQuery scheduleQuery;
    private final SubstituteRanker ranker;
    private final Clock clock;

    /** The ranker is built on the same rules bean the reassign check will use, so the two can never disagree. */
    VisitService(VisitRepository visits, ScheduleQuery scheduleQuery, ScheduleRules scheduleRules, Clock clock) {
        this.visits = visits;
        this.scheduleQuery = scheduleQuery;
        this.ranker = new SubstituteRanker(scheduleRules);
        this.clock = clock;
    }

    /**
     * The cleaners who could take the visit, best first, and the blocked ones with why. Only for an open visit or
     * one with a tuuraaja, on a day that isn't past (422 otherwise). Read in one transaction, so the day is one
     * consistent picture.
     */
    @Transactional(readOnly = true)
    public List<CandidateEvaluation> substitutes(long visitId) {
        Visit visit = visits.findById(visitId).orElseThrow(() -> new NotFoundException("Visit", visitId));
        LocalDate today = LocalDate.now(clock);
        RuleViolationException.throwIfAny(VisitChecks.substitutes(visit, today));
        ScheduleInput input = scheduleQuery.forVisit(visit, today);
        return ranker.rank(input.visit(), input.cleaners(), input.day());
    }

}
