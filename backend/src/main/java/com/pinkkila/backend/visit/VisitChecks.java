package com.pinkkila.backend.visit;

import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.scheduling.ViolationCode;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Whether a change to a visit may happen at all, before anyone's day is looked at: a new tuuraaja, a new time or a
 * cancellation. The services run these first, then {@link ScheduleRules} for the cleaner who would have the visit,
 * and both kinds of violation come back in the same 422.
 *
 * <p>Pure: "today" is a parameter that the services take from the injected Clock. Only the date counts, never the
 * time of day, so the demo works whenever it is opened: at 16:00, today's 9:00 visit can still be changed.
 */
public final class VisitChecks {

    private VisitChecks() {
    }

    /**
     * May anyone be suggested? Only for an open visit or one that already has a tuuraaja, on a day that isn't past.
     *
     * @return the broken checks in the order of {@link ViolationCode}; empty means allowed
     */
    public static List<Violation> substitutes(Visit visit, LocalDate today) {
        return check(visit, null, today);
    }

    /**
     * May {@code targetCleanerId} become the visit's tuuraaja? The checks of {@link #substitutes}, and two about the
     * target: it can't be the regular cleaner (that is what reschedule does), and it can't be the tuuraaja the visit
     * already has (that would change nothing).
     *
     * @return the broken checks in the order of {@link ViolationCode}; empty means allowed
     */
    public static List<Violation> reassign(Visit visit, long targetCleanerId, LocalDate today) {
        return check(visit, targetCleanerId, today);
    }

    /**
     * May the visit be moved at all? Any visit that isn't past or cancelled: open, with a tuuraaja or with its
     * vakiosiivooja. A move always puts it back on its vakiosiivooja.
     *
     * @return the broken checks in the order of {@link ViolationCode}; empty means allowed
     */
    public static List<Violation> rescheduleOptions(Visit visit, LocalDate today) {
        List<Violation> violations = new ArrayList<>();
        if (visit.visitDate().isBefore(today)) {
            violations.add(Violation.of(ViolationCode.DATE_IN_PAST));
        }
        if (visit.status() == VisitStatus.CANCELLED) {
            violations.add(Violation.of(ViolationCode.VISIT_CANCELLED));
        }
        return List.copyOf(violations);
    }

    /**
     * May the visit be moved to {@code newDate} at {@code newStart}? The checks of {@link #rescheduleOptions}, a new
     * date that isn't past, and a time that isn't the visit's own: the rules leave the visit out of its cleaner's day,
     * so its own time would pass them, and the move would change nothing.
     *
     * @return the broken checks in the order of {@link ViolationCode}; empty means allowed
     */
    public static List<Violation> reschedule(Visit visit, LocalDate newDate, LocalTime newStart, LocalDate today) {
        List<Violation> violations = new ArrayList<>();
        // Once, whether the visit's own day or the new one is past.
        if (visit.visitDate().isBefore(today) || newDate.isBefore(today)) {
            violations.add(Violation.of(ViolationCode.DATE_IN_PAST));
        }
        if (visit.status() == VisitStatus.CANCELLED) {
            violations.add(Violation.of(ViolationCode.VISIT_CANCELLED));
        }
        if (newDate.equals(visit.visitDate()) && newStart.equals(visit.startTime())) {
            violations.add(Violation.of(ViolationCode.SAME_TIME));
        }
        return List.copyOf(violations);
    }

    /**
     * May the visit be cancelled? Only an open one, on a day that isn't past: cancelling is the last resort when
     * nobody can take the visit, and its message ("valitettavasti peruttu") fits only a cancellation by the company.
     *
     * @return the broken checks in the order of {@link ViolationCode}; empty means allowed
     */
    public static List<Violation> cancel(Visit visit, LocalDate today) {
        List<Violation> violations = new ArrayList<>();
        if (visit.visitDate().isBefore(today)) {
            violations.add(Violation.of(ViolationCode.DATE_IN_PAST));
        }
        switch (visit.status()) {
            case NEEDS_REASSIGNMENT -> {
            }
            case SCHEDULED -> violations.add(Violation.of(ViolationCode.VISIT_NOT_OPEN));
            // Only this, not also "not open": the supervisor needs the one reason that applies.
            case CANCELLED -> violations.add(Violation.of(ViolationCode.VISIT_CANCELLED));
        }
        return List.copyOf(violations);
    }

    /** @param targetCleanerId null when nobody has been chosen yet */
    private static List<Violation> check(Visit visit, @Nullable Long targetCleanerId, LocalDate today) {
        List<Violation> violations = new ArrayList<>();
        if (visit.visitDate().isBefore(today)) {
            violations.add(Violation.of(ViolationCode.DATE_IN_PAST));
        }
        if (visit.status() == VisitStatus.CANCELLED) {
            violations.add(Violation.of(ViolationCode.VISIT_CANCELLED));
        }
        // "Vakiosiivoojasi on estynyt" must never go to a customer whose vakiosiivooja isn't away.
        boolean withRegularCleaner = visit.status() == VisitStatus.SCHEDULED && !visit.hasSubstitute();
        boolean targetIsRegular = Objects.equals(targetCleanerId, visit.regularCleanerId().getId());
        if (withRegularCleaner || targetIsRegular) {
            violations.add(Violation.of(ViolationCode.NO_SUBSTITUTE_NEEDED));
        }
        if (visit.hasSubstitute() && Objects.equals(targetCleanerId, visit.assignedCleanerId().getId())) {
            violations.add(Violation.of(ViolationCode.ALREADY_ASSIGNED));
        }
        return List.copyOf(violations);
    }

}
