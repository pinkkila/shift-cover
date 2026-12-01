package com.pinkkila.backend.visit;

import com.pinkkila.backend.audit.ChangeEvent;
import com.pinkkila.backend.audit.ChangeEventRepository;
import com.pinkkila.backend.audit.ChangeEventType;
import com.pinkkila.backend.audit.ChangeSummaries;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.scheduling.Candidate;
import com.pinkkila.backend.scheduling.CandidateEvaluation;
import com.pinkkila.backend.scheduling.CleanerSummary;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.SubstituteRanker;
import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.shared.DatabaseConstraints;
import com.pinkkila.backend.shared.NotFoundException;
import com.pinkkila.backend.shared.RuleViolationException;
import com.pinkkila.backend.shared.VersionConflictException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The actions on one visit: suggestions and reassign. Reschedule and cancel come in milestone 3. */
@Service
class VisitService {

    private static final Logger log = LoggerFactory.getLogger(VisitService.class);

    /** A changed visit: who has it now, its customer, and the message drafted for them. */
    record VisitChange(Visit visit, CleanerSummary assignedCleaner, Customer customer, String customerMessage) {
    }

    private final VisitRepository visits;
    private final CustomerRepository customers;
    private final ChangeEventRepository changeEvents;
    private final ScheduleQuery scheduleQuery;
    private final ScheduleRules scheduleRules;
    private final SubstituteRanker ranker;
    private final Clock clock;

    /** The ranker is built on the same rules the reassign checks, so a suggestion is never refused for a rule. */
    VisitService(VisitRepository visits, CustomerRepository customers, ChangeEventRepository changeEvents,
                 ScheduleQuery scheduleQuery, ScheduleRules scheduleRules, Clock clock) {
        this.visits = visits;
        this.customers = customers;
        this.changeEvents = changeEvents;
        this.scheduleQuery = scheduleQuery;
        this.scheduleRules = scheduleRules;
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
        Visit visit = findVisit(visitId);
        LocalDate today = LocalDate.now(clock);
        RuleViolationException.throwIfAny(VisitChecks.substitutes(visit, today));
        ScheduleInput input = scheduleQuery.forVisit(visit, today);
        return ranker.rank(input.visit(), input.cleaners(), input.day());
    }

    /**
     * Makes {@code cleanerId} the visit's tuuraaja. The visit and its change event are written in one transaction,
     * so the change log never shows a change that didn't happen, or misses one that did.
     *
     * @param version the version of the visit the supervisor saw: a mismatch means their screen is stale (409)
     */
    @Transactional
    public VisitChange reassign(long visitId, long cleanerId, int version) {
        Visit visit = findVisit(visitId);
        if (!Objects.equals(visit.version(), version)) {
            throw new VersionConflictException(visitId);
        }
        LocalDate today = LocalDate.now(clock);
        ScheduleInput input = scheduleQuery.forVisit(visit, today);
        Candidate target = input.cleaners().stream()
                .filter(cleaner -> cleaner.cleaner().id() == cleanerId)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Cleaner", cleanerId));

        // The action checks and the scheduling rules in one answer, so the supervisor sees every reason at once.
        List<Violation> violations = new ArrayList<>(VisitChecks.reassign(visit, cleanerId, today));
        violations.addAll(scheduleRules.check(target.profile(), input.visit().planned(),
                input.day().otherVisitsOf(cleanerId, visitId), input.day().absencesOf(cleanerId)));
        RuleViolationException.throwIfAny(violations);

        Visit saved = save(visit.withAssignedCleaner(AggregateReference.to(cleanerId))
                .withStatus(VisitStatus.SCHEDULED), cleanerId);
        Customer customer = customers.findById(visit.customerId().getId()).orElseThrow();
        changeEvents.save(new ChangeEvent(null, AggregateReference.to(visitId), null,
                ChangeEventType.VISIT_REASSIGNED, ChangeEvent.DEMO_ACTOR,
                ChangeSummaries.visitReassigned(customer.lastName(), visit.visitDate(), visit.startTime(),
                        target.cleaner().firstName(), previousTuuraaja(visit, input)),
                clock.instant()));

        log.info("visit.reassigned visitId={} cleanerId={}", visitId, cleanerId);
        return new VisitChange(saved, target.cleaner(), customer,
                CustomerMessages.reassigned(customer.firstName(), visit, target.cleaner().firstName()));
    }

    private Visit findVisit(long visitId) {
        return visits.findById(visitId).orElseThrow(() -> new NotFoundException("Visit", visitId));
    }

    /**
     * Saves the reassigned visit. If the exclusion constraint refuses it, another change booked the cleaner after
     * this request's check: a race the service can't see, so it is logged as a warning before the 409.
     */
    private Visit save(Visit visit, long cleanerId) {
        try {
            return visits.save(visit);
        } catch (DataIntegrityViolationException ex) {
            if (DatabaseConstraints.VISIT_CLEANER_OVERLAP.equals(DatabaseConstraints.violatedBy(ex))) {
                log.warn("schedule.conflict.db visitId={} cleanerId={}", visit.id(), cleanerId);
            }
            throw ex;
        }
    }

    /** The tuuraaja the visit had before, for the change log; null if it was with its vakiosiivooja. */
    private static @Nullable String previousTuuraaja(Visit visit, ScheduleInput input) {
        if (!visit.hasSubstitute()) {
            return null;
        }
        long previousId = visit.assignedCleanerId().getId();
        return input.cleaners().stream()
                .filter(cleaner -> cleaner.cleaner().id() == previousId)
                .map(cleaner -> cleaner.cleaner().firstName())
                .findFirst()
                .orElse(null);
    }

}
