package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.PetType;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The hard scheduling rules. The ranker, the slot finder, the reassign and reschedule checks and the demo data
 * generator all call this one method, so the suggestions and the final save can never disagree.
 *
 * <p>Pure and without state. It is an instance method only so that a test can replace the rules: the services get
 * the one instance that {@code ScheduleRulesConfig} registers, and the safety-net test swaps it for a stub that
 * allows everything, to prove that the database still refuses a double booking.
 */
public class ScheduleRules {

    /**
     * Two visits of a cleaner always have a half-hour (lunch) break between them, after the travel. It is a break,
     * not working time, so {@code maxMinutesPerDay} doesn't count it. The demo data generator spaces visits with it.
     */
    public static final int BREAK_BETWEEN_VISITS_MINUTES = 30;

    /**
     * Checks whether {@code cleaner} can take {@code proposed}.
     *
     * @param otherVisitsThatDay the cleaner's other non-cancelled visits on the same date, without the proposed one
     * @param absences the cleaner's absences
     * @return the broken rules in a fixed order; empty means allowed
     */
    public List<Violation> check(CleanerProfile cleaner, PlannedVisit proposed,
                                 List<PlannedVisit> otherVisitsThatDay, List<AbsencePeriod> absences) {
        List<Violation> violations = new ArrayList<>();
        if (absences.stream().anyMatch(absence -> absence.covers(proposed.date()))) {
            violations.add(Violation.of(ViolationCode.CLEANER_ABSENT));
        }
        if (otherVisitsThatDay.stream().anyMatch(other -> overlaps(other, proposed))) {
            violations.add(Violation.of(ViolationCode.OVERLAP));
        }
        if (!withinWorkingHours(cleaner, proposed)) {
            violations.add(Violation.of(ViolationCode.OUTSIDE_WORKING_HOURS));
        }
        if (workingMinutes(proposed, otherVisitsThatDay) > cleaner.maxMinutesPerDay()) {
            violations.add(Violation.of(ViolationCode.MAX_MINUTES_EXCEEDED));
        }
        // In the enum's order, whatever the order of the set.
        for (RestrictionType restriction : RestrictionType.values()) {
            if (cleaner.restrictions().contains(restriction) && forbids(restriction, proposed.pets())) {
                violations.add(new Violation(ViolationCode.PET_RESTRICTION, restriction.label()));
            }
        }
        return List.copyOf(violations);
    }

    /**
     * Two visits fit the same day only if one of them ends, and the cleaner has travelled to the other and had the
     * break, before the other starts. Checking every pair gives the same result as checking only the neighbours,
     * because each leg adds its own buffer and break.
     */
    private static boolean overlaps(PlannedVisit a, PlannedVisit b) {
        return !fitsBefore(a, b) && !fitsBefore(b, a);
    }

    private static boolean fitsBefore(PlannedVisit first, PlannedVisit second) {
        int gap = TravelTime.minutes(first.location(), second.location()) + BREAK_BETWEEN_VISITS_MINUTES;
        return !first.endsAt().plusMinutes(gap).isAfter(second.startsAt());
    }

    /** Monday to Friday, from the start of the working day to its end. */
    private static boolean withinWorkingHours(CleanerProfile cleaner, PlannedVisit visit) {
        DayOfWeek day = visit.date().getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return false;
        }
        return !visit.startsAt().isBefore(visit.date().atTime(cleaner.workStart()))
                && !visit.endsAt().isAfter(visit.date().atTime(cleaner.workEnd()));
    }

    /**
     * The visit minutes plus the travel between consecutive visits, in time order. Travel between customers is
     * working time; the trips from home and back home, and the breaks between visits, are not.
     */
    private static int workingMinutes(PlannedVisit proposed, List<PlannedVisit> otherVisitsThatDay) {
        List<PlannedVisit> day = Stream.concat(otherVisitsThatDay.stream(), Stream.of(proposed))
                .sorted(Comparator.comparing(PlannedVisit::startsAt))
                .toList();
        int minutes = 0;
        for (int i = 0; i < day.size(); i++) {
            minutes += day.get(i).durationMinutes();
            if (i > 0) {
                minutes += TravelTime.minutes(day.get(i - 1).location(), day.get(i).location());
            }
        }
        return minutes;
    }

    private static boolean forbids(RestrictionType restriction, Set<PetType> pets) {
        return switch (restriction) {
            case NO_DOGS -> pets.contains(PetType.DOG);
            case NO_CATS -> pets.contains(PetType.CAT);
        };
    }

}
