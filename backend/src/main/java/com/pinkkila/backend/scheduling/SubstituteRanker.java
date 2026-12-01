package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.scheduling.CandidateEvaluation.Blocked;
import com.pinkkila.backend.scheduling.CandidateEvaluation.Eligible;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Ranks the cleaners who could take a visit, with the reasons in Finnish. Pure: everything comes in as arguments.
 * Each candidate goes through the same {@link ScheduleRules} that a reassign checks, so a suggestion can never be
 * refused when it is chosen (apart from a change made in between, which the version check catches).
 *
 * <p>The score only orders the eligible cleaners:
 * {@code 10 × min(past visits at the customer, 4) − 5 × km from the previous location − minutes already planned
 * that day ÷ 15}. Having been there is a strong bonus, capped at 40 points, the same as 8 km, so it never beats a
 * trip more than 8 km shorter. Of two otherwise equal cleaners, the one with the lighter day comes first.
 */
public class SubstituteRanker {

    private static final int POINTS_PER_PAST_VISIT = 10;
    private static final int MOST_PAST_VISITS_COUNTED = 4;
    private static final int POINTS_PER_KM = 5;
    private static final int PLANNED_MINUTES_PER_POINT = 15;
    private static final Locale FINNISH = Locale.forLanguageTag("fi-FI");

    private static final Comparator<CandidateEvaluation> BY_NAME = Comparator
            .comparing((CandidateEvaluation evaluation) -> evaluation.cleaner().firstName())
            .thenComparingLong(evaluation -> evaluation.cleaner().id());

    private final ScheduleRules rules;

    public SubstituteRanker(ScheduleRules rules) {
        this.rules = rules;
    }

    /**
     * @param candidates every cleaner; the visit's regular cleaner and its current assignee are left out, because
     *                   the regular cleaner is what reschedule restores and the current tuuraaja is already on it
     * @return the eligible cleaners, best first (ties by first name), then the blocked ones by first name
     */
    public List<CandidateEvaluation> rank(VisitToFill visit, List<Candidate> candidates, DayContext day) {
        List<Eligible> eligible = new ArrayList<>();
        List<Blocked> blocked = new ArrayList<>();
        for (Candidate candidate : candidates) {
            long cleanerId = candidate.cleaner().id();
            if (cleanerId == visit.assignedCleanerId() || cleanerId == visit.regularCleanerId()) {
                continue;
            }
            // The visit itself is never on anyone's day: it would otherwise overlap with itself.
            List<PlannedVisit> others = day.visitsOf(cleanerId).stream()
                    .filter(other -> other.id() != visit.id())
                    .map(DayVisit::planned)
                    .toList();
            List<Violation> violations = rules.check(candidate.profile(), visit.planned(), others,
                    day.absencesOf(cleanerId));
            if (violations.isEmpty()) {
                eligible.add(evaluate(candidate, visit.planned(), others, day.pastVisitsOf(cleanerId)));
            } else {
                blocked.add(new Blocked(candidate.cleaner(), violations));
            }
        }
        eligible.sort(Comparator.comparingInt(Eligible::score).reversed().thenComparing(BY_NAME));
        blocked.sort(BY_NAME);
        return Stream.<CandidateEvaluation>concat(eligible.stream(), blocked.stream()).toList();
    }

    private static Eligible evaluate(Candidate candidate, PlannedVisit visit, List<PlannedVisit> others,
                                     int pastVisits) {
        // The last visit that day that ends before this one starts; without one, the trip starts from home.
        Optional<PlannedVisit> previous = others.stream()
                .filter(other -> !other.endsAt().isAfter(visit.startsAt()))
                .max(Comparator.comparing(PlannedVisit::endsAt));
        GeoPoint from = previous.map(PlannedVisit::location).orElse(candidate.profile().home());
        double km = from.distanceKmTo(visit.location());
        int plannedMinutes = others.stream().mapToInt(PlannedVisit::durationMinutes).sum();

        double score = POINTS_PER_PAST_VISIT * Math.min(pastVisits, MOST_PAST_VISITS_COUNTED)
                - POINTS_PER_KM * km
                - (double) plannedMinutes / PLANNED_MINUTES_PER_POINT;

        List<Reason> reasons = new ArrayList<>();
        if (pastVisits > 0) {
            reasons.add(visitedBefore(pastVisits));
        }
        reasons.add(distance(km, previous.isPresent()));
        reasons.add(dayLoad(others.size()));
        return new Eligible(candidate.cleaner(), (int) Math.round(score), List.copyOf(reasons));
    }

    /** Every past visit counts here, also above the score's cap: the supervisor sees the real number. */
    private static Reason visitedBefore(int times) {
        String text = times == 1 ? "Käynyt asiakkaalla kerran" : "Käynyt asiakkaalla " + times + " kertaa";
        return new Reason(ReasonCode.VISITED_BEFORE, text);
    }

    /** The straight-line distance with a decimal comma: "1,2 km edellisestä kohteesta", "2,8 km kotoa". */
    private static Reason distance(double km, boolean fromPreviousVisit) {
        String from = fromPreviousVisit ? "edellisestä kohteesta" : "kotoa";
        return new Reason(ReasonCode.DISTANCE, String.format(FINNISH, "%.1f km %s", km, from));
    }

    /** "Samana päivänä", not "tänään": the visit can be on another day. */
    private static Reason dayLoad(int otherVisits) {
        String text = switch (otherVisits) {
            case 0 -> "Ei muita käyntejä samana päivänä";
            case 1 -> "1 muu käynti samana päivänä";
            default -> otherVisits + " muuta käyntiä samana päivänä";
        };
        return new Reason(ReasonCode.DAY_LOAD, text);
    }

}
