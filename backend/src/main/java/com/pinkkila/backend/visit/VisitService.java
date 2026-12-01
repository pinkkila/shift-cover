package com.pinkkila.backend.visit;

import com.pinkkila.backend.audit.ChangeEvent;
import com.pinkkila.backend.audit.ChangeEventRepository;
import com.pinkkila.backend.audit.ChangeEventType;
import com.pinkkila.backend.audit.ChangeSummaries;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.scheduling.Candidate;
import com.pinkkila.backend.scheduling.CandidateEvaluation;
import com.pinkkila.backend.scheduling.CleanerSummary;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.SlotFinder;
import com.pinkkila.backend.scheduling.SlotFinder.Slot;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The actions on one visit: a tuuraaja (suggestions and reassign), a new time (free times and reschedule), and as
 * the last resort for an open visit, a cancellation.
 */
@Service
class VisitService {

    private static final Logger log = LoggerFactory.getLogger(VisitService.class);

    /** A changed visit: who has it now, its customer, and the message drafted for them. */
    record VisitChange(Visit visit, CleanerSummary assignedCleaner, Customer customer, String customerMessage) {
    }

    private final VisitRepository visits;
    private final CustomerRepository customers;
    private final CleanerRepository cleaners;
    private final ChangeEventRepository changeEvents;
    private final ScheduleQuery scheduleQuery;
    private final ScheduleRules scheduleRules;
    private final SubstituteRanker ranker;
    private final SlotFinder slotFinder;
    private final Clock clock;

    /**
     * The ranker and the slot finder are built on the same rules that reassign and reschedule check, so a suggestion
     * is never refused for a rule.
     */
    VisitService(VisitRepository visits, CustomerRepository customers, CleanerRepository cleaners,
                 ChangeEventRepository changeEvents, ScheduleQuery scheduleQuery, ScheduleRules scheduleRules,
                 Clock clock) {
        this.visits = visits;
        this.customers = customers;
        this.cleaners = cleaners;
        this.changeEvents = changeEvents;
        this.scheduleQuery = scheduleQuery;
        this.scheduleRules = scheduleRules;
        this.ranker = new SubstituteRanker(scheduleRules);
        this.slotFinder = new SlotFinder(scheduleRules);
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

    /**
     * Free times to move the visit to, for its vakiosiivooja: from the next weekday after today, over at most
     * {@code days} days. For any visit that isn't cancelled or on a past day (422 otherwise). Read in one
     * transaction, so the days are one consistent picture.
     */
    @Transactional(readOnly = true)
    public List<Slot> rescheduleOptions(long visitId, int days) {
        Visit visit = findVisit(visitId);
        LocalDate today = LocalDate.now(clock);
        RuleViolationException.throwIfAny(VisitChecks.rescheduleOptions(visit, today));
        LocalDate from = SlotFinder.firstDay(today);
        MoveInput input = scheduleQuery.forMove(visit, from, from.plusDays(days - 1));
        return slotFinder.find(input.visit(), input.regularCleaner().profile(), input.calendar(), from, days);
    }

    /**
     * Moves the visit to {@code newDate} at {@code newStart}, back on its vakiosiivooja. Also the normal "siirrä
     * käynti" from the board. The visit and its change event are written in one transaction.
     *
     * @param version the version of the visit the supervisor saw: a mismatch means their screen is stale (409)
     */
    @Transactional
    public VisitChange reschedule(long visitId, LocalDate newDate, LocalTime newStart, int version) {
        Visit visit = findVisit(visitId);
        if (!Objects.equals(visit.version(), version)) {
            throw new VersionConflictException(visitId);
        }
        LocalDate today = LocalDate.now(clock);
        MoveInput input = scheduleQuery.forMove(visit, newDate, newDate);
        Candidate regularCleaner = input.regularCleaner();

        // The checks and the vakiosiivooja's rules in one answer, so the supervisor sees every reason at once.
        List<Violation> violations = new ArrayList<>(VisitChecks.reschedule(visit, newDate, newStart, today));
        violations.addAll(scheduleRules.check(regularCleaner.profile(),
                input.visit().planned().movedTo(newDate, newStart),
                input.calendar().otherVisitsOn(newDate, visitId), input.calendar().absences()));
        RuleViolationException.throwIfAny(violations);

        long cleanerId = regularCleaner.cleaner().id();
        Visit saved = save(visit.rescheduledTo(newDate, newStart), cleanerId);
        Customer customer = customers.findById(visit.customerId().getId()).orElseThrow();
        changeEvents.save(new ChangeEvent(null, AggregateReference.to(visitId), null,
                ChangeEventType.VISIT_RESCHEDULED, ChangeEvent.DEMO_ACTOR,
                ChangeSummaries.visitRescheduled(customer.lastName(), visit.visitDate(), visit.startTime(),
                        newDate, newStart),
                clock.instant()));

        log.info("visit.rescheduled visitId={} cleanerId={}", visitId, cleanerId);
        // The message's variant depends on the visit as it was: open because of an absence, or scheduled.
        return new VisitChange(saved, regularCleaner.cleaner(), customer,
                CustomerMessages.moved(customer.firstName(), visit, newDate, newStart));
    }

    /**
     * Cancels an open visit: the last resort when nobody can take it and the customer doesn't get a new time. The
     * visit stays with its cleaner, so the board shows it faded with "Peruttu", as the change log does, but it no
     * longer blocks anyone's time. The visit and its change event are written in one transaction.
     *
     * @param version the version of the visit the supervisor saw: a mismatch means their screen is stale (409)
     */
    @Transactional
    public VisitChange cancel(long visitId, int version) {
        Visit visit = findVisit(visitId);
        if (!Objects.equals(visit.version(), version)) {
            throw new VersionConflictException(visitId);
        }
        RuleViolationException.throwIfAny(VisitChecks.cancel(visit, LocalDate.now(clock)));

        // A cancelled visit blocks nothing, so the exclusion constraint can't refuse this save.
        Visit saved = visits.save(visit.withStatus(VisitStatus.CANCELLED));
        Customer customer = customers.findById(visit.customerId().getId()).orElseThrow();
        Cleaner assigned = cleaners.findById(visit.assignedCleanerId().getId()).orElseThrow();
        changeEvents.save(new ChangeEvent(null, AggregateReference.to(visitId), null,
                ChangeEventType.VISIT_CANCELLED, ChangeEvent.DEMO_ACTOR,
                ChangeSummaries.visitCancelled(customer.lastName(), visit.visitDate(), visit.startTime()),
                clock.instant()));

        log.info("visit.cancelled visitId={}", visitId);
        return new VisitChange(saved,
                new CleanerSummary(visit.assignedCleanerId().getId(), assigned.firstName()),
                customer, CustomerMessages.cancelled(customer.firstName(), visit));
    }

    private Visit findVisit(long visitId) {
        return visits.findById(visitId).orElseThrow(() -> new NotFoundException("Visit", visitId));
    }

    /**
     * Saves the changed visit. If the exclusion constraint refuses it, another change booked the cleaner after this
     * request's check: a race the service can't see, so it is logged as a warning before the 409.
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
