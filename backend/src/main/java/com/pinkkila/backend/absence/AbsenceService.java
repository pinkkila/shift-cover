package com.pinkkila.backend.absence;

import com.pinkkila.backend.audit.ChangeEvent;
import com.pinkkila.backend.audit.ChangeEventRepository;
import com.pinkkila.backend.audit.ChangeEventType;
import com.pinkkila.backend.audit.ChangeSummaries;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.shared.AbsenceAlreadyExistsException;
import com.pinkkila.backend.shared.NotFoundException;
import com.pinkkila.backend.shared.RuleViolationException;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import com.pinkkila.backend.visit.VisitStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Reporting an absence: the exception that starts the morning scramble. */
@Service
class AbsenceService {

    private static final Logger log = LoggerFactory.getLogger(AbsenceService.class);

    /** The absence and the visits it left open, in time order. */
    record ReportedAbsence(Absence absence, List<Visit> flaggedVisits) {
    }

    private final CleanerRepository cleaners;
    private final AbsenceRepository absences;
    private final VisitRepository visits;
    private final ChangeEventRepository changeEvents;
    private final Clock clock;

    AbsenceService(CleanerRepository cleaners, AbsenceRepository absences, VisitRepository visits,
                   ChangeEventRepository changeEvents, Clock clock) {
        this.cleaners = cleaners;
        this.absences = absences;
        this.visits = visits;
        this.changeEvents = changeEvents;
        this.clock = clock;
    }

    /**
     * Saves the absence and marks the cleaner's visits in its range open, in one transaction with the change event,
     * so the change log never shows a change that didn't happen.
     *
     * <p>The flagged visits include those where the cleaner is the tuuraaja: a tuuraaja who falls ill leaves the
     * visit open again. Each one is saved through the repository, so its version goes up, and a dialog opened
     * before the absence gets a 409 instead of changing the visit on a stale screen.
     */
    @Transactional
    public ReportedAbsence report(long cleanerId, LocalDate startDate, LocalDate endDate, AbsenceType type) {
        Cleaner cleaner = cleaners.findById(cleanerId).orElseThrow(() -> new NotFoundException("Cleaner", cleanerId));
        RuleViolationException.throwIfAny(AbsenceChecks.report(startDate, endDate, LocalDate.now(clock)));
        if (absences.existsOverlapping(cleanerId, startDate, endDate)) {
            throw new AbsenceAlreadyExistsException(cleanerId);
        }

        Absence absence = absences.save(new Absence(null, AggregateReference.to(cleanerId), startDate, endDate, type,
                clock.instant()));
        List<Visit> flagged = visits.saveAll(visits.findNotCancelledAssignedTo(cleanerId, startDate, endDate).stream()
                .map(visit -> visit.withStatus(VisitStatus.NEEDS_REASSIGNMENT))
                .toList());
        changeEvents.save(new ChangeEvent(null, null, AggregateReference.to(absence.id()),
                ChangeEventType.ABSENCE_REPORTED, ChangeEvent.DEMO_ACTOR,
                ChangeSummaries.absenceReported(cleaner.firstName(), startDate, endDate, flagged.size()),
                clock.instant()));

        // IDs and counts only: never the cleaner's name or the absence type.
        log.info("absence.reported absenceId={} cleanerId={} days={} affectedVisits={}", absence.id(), cleanerId,
                ChronoUnit.DAYS.between(startDate, endDate) + 1, flagged.size());
        return new ReportedAbsence(absence, flagged);
    }

}
