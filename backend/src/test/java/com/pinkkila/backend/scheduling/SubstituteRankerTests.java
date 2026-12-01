package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.scheduling.CandidateEvaluation.Blocked;
import com.pinkkila.backend.scheduling.CandidateEvaluation.Eligible;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.pinkkila.backend.scheduling.ReasonCode.DAY_LOAD;
import static com.pinkkila.backend.scheduling.ReasonCode.DISTANCE;
import static com.pinkkila.backend.scheduling.ReasonCode.VISITED_BEFORE;
import static com.pinkkila.backend.scheduling.ViolationCode.CLEANER_ABSENT;
import static com.pinkkila.backend.scheduling.ViolationCode.OVERLAP;
import static com.pinkkila.backend.scheduling.ViolationCode.PET_RESTRICTION;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The ranker on hand-made days. Homes and visits lie due north of the customer, where the haversine distance is
 * exactly the arc, so "2,8 km" in a test is 2.8 km. The tests pin orders and texts, never the score's numbers.
 */
class SubstituteRankerTests {

    private static final ScheduleRules RULES = new ScheduleRules();
    private static final double KM_PER_DEGREE_OF_LATITUDE = 6371.0 * Math.PI / 180;

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final GeoPoint CUSTOMER = new GeoPoint(60.20, 24.95);
    private static final long VISIT_ID = 41;
    private static final long AINO = 1;

    private final SubstituteRanker ranker = new SubstituteRanker(RULES);

    // The order

    @Test
    void fourPastVisitsBeatATrip7KmShorterButNot9() {
        Candidate dani = candidate(3, "Dani", 1);
        DayContext beaHasBeenThere = day().pastVisits(2, 4).build();

        assertThat(names(ranker.rank(open(), List.of(dani, candidate(2, "Bea", 8)), beaHasBeenThere)))
                .containsExactly("Bea", "Dani");
        assertThat(names(ranker.rank(open(), List.of(dani, candidate(2, "Bea", 10)), beaHasBeenThere)))
                .containsExactly("Dani", "Bea");
    }

    @Test
    void historyIsCappedSoTenVisitsCountAsFour() {
        DayContext beaHasBeenThereOften = day().pastVisits(2, 10).build();

        assertThat(names(ranker.rank(open(), List.of(candidate(3, "Dani", 1), candidate(2, "Bea", 10)),
                beaHasBeenThereOften)))
                .containsExactly("Dani", "Bea");
    }

    @Test
    void aLighterDayWinsWhenTheRestIsEqual() {
        // Both live 2 km away and have never been there. Carita's other visit is later in the day, so her trip
        // still starts from home. Without the load she would come first by name.
        DayContext day = day().visit(4, 50, "14:00", 120, north(2)).build();

        assertThat(names(ranker.rank(open(), List.of(candidate(4, "Carita", 2), candidate(3, "Dani", 2)), day)))
                .containsExactly("Dani", "Carita");
    }

    @Test
    void equalCandidatesComeInFirstNameOrder() {
        assertThat(names(ranker.rank(open(), List.of(candidate(5, "Eero", 2), candidate(2, "Bea", 2)), day().build())))
                .containsExactly("Bea", "Eero");
    }

    @Test
    void theBlockedComeAfterTheEligibleInFirstNameOrder() {
        // Greta is far but free; Fanni has a visit at the same time and Aaro is absent.
        DayContext day = day().absent(7).visit(6, 50, "10:30", 60, north(1)).build();

        List<CandidateEvaluation> ranked = ranker.rank(open(),
                List.of(candidate(6, "Fanni", 1), candidate(8, "Greta", 20), candidate(7, "Aaro", 1)), day);

        assertThat(names(ranked)).containsExactly("Greta", "Aaro", "Fanni");
        assertThat(ranked).extracting(evaluation -> evaluation.getClass().getSimpleName())
                .containsExactly("Eligible", "Blocked", "Blocked");
    }

    // Who is a candidate

    @Test
    void neitherTheRegularCleanerNorTheCurrentTuuraajaIsOfferedAgain() {
        VisitToFill byBea = new VisitToFill(VISIT_ID, 2, AINO, liisasVisit(Set.of()));

        List<CandidateEvaluation> ranked = ranker.rank(byBea,
                List.of(candidate(AINO, "Aino", 1), candidate(2, "Bea", 1), candidate(3, "Dani", 1)), day().build());

        assertThat(names(ranked)).containsExactly("Dani");
    }

    @Test
    void theVisitItselfIsLeftOutOfEveryCleanersDay() {
        // However the day was loaded, the visit is never compared with itself.
        DayContext day = day().visit(2, VISIT_ID, "10:00", 120, CUSTOMER).build();

        assertThat(ranker.rank(open(), List.of(candidate(2, "Bea", 1)), day)).singleElement()
                .isInstanceOfSatisfying(Eligible.class, bea -> assertThat(bea.reasons())
                        .contains(new Reason(DAY_LOAD, "Ei muita käyntejä samana päivänä")));
    }

    // The reasons

    @Test
    void theReasonsSayWhyInFinnish() {
        // Bea has been there twice, comes from her 7:30 visit 1.2 km away and has one other visit that day.
        DayContext day = day().pastVisits(2, 2).visit(2, 50, "07:30", 90, north(1.2)).build();

        assertThat(onlyEligible(ranker.rank(open(), List.of(candidate(2, "Bea", 5)), day)).reasons())
                .containsExactly(
                        new Reason(VISITED_BEFORE, "Käynyt asiakkaalla 2 kertaa"),
                        new Reason(DISTANCE, "1,2 km edellisestä kohteesta"),
                        new Reason(DAY_LOAD, "1 muu käynti samana päivänä"));
    }

    @ParameterizedTest(name = "{0} past visits: {1}")
    @CsvSource({"1, Käynyt asiakkaalla kerran", "4, Käynyt asiakkaalla 4 kertaa", "6, Käynyt asiakkaalla 6 kertaa"})
    void theHistoryReasonCountsEveryPastVisitEvenAboveTheCap(int pastVisits, String text) {
        DayContext day = day().pastVisits(2, pastVisits).build();

        assertThat(onlyEligible(ranker.rank(open(), List.of(candidate(2, "Bea", 1)), day)).reasons())
                .first().isEqualTo(new Reason(VISITED_BEFORE, text));
    }

    @Test
    void withoutVisitsThatDayTheTripIsFromHomeAndThereIsNoHistoryReason() {
        assertThat(onlyEligible(ranker.rank(open(), List.of(candidate(3, "Dani", 2.8)), day().build())).reasons())
                .containsExactly(
                        new Reason(DISTANCE, "2,8 km kotoa"),
                        new Reason(DAY_LOAD, "Ei muita käyntejä samana päivänä"));
    }

    @Test
    void theTripIsFromTheLastVisitBeforeThisOneNeverFromALaterOne() {
        // Home is 5 km away. Of the earlier visits, the 8:45 one is the last; the 14:00 one is after this visit.
        // Short visits, so the morning fits with the travel and the breaks.
        DayContext day = day()
                .visit(3, 50, "07:30", 20, north(3))
                .visit(3, 51, "08:45", 30, north(1))
                .visit(3, 52, "14:00", 60, north(0.5))
                .build();

        assertThat(onlyEligible(ranker.rank(open(), List.of(candidate(3, "Dani", 5)), day)).reasons())
                .containsExactly(
                        new Reason(DISTANCE, "1,0 km edellisestä kohteesta"),
                        new Reason(DAY_LOAD, "3 muuta käyntiä samana päivänä"));
    }

    @Test
    void twoOtherVisitsUseThePartitive() {
        DayContext day = day().visit(3, 50, "07:30", 60, north(1)).visit(3, 51, "14:00", 60, north(1)).build();

        assertThat(onlyEligible(ranker.rank(open(), List.of(candidate(3, "Dani", 1)), day)).reasons())
                .contains(new Reason(DAY_LOAD, "2 muuta käyntiä samana päivänä"));
    }

    // The blockers

    @Test
    void aBlockedCandidateKeepsEveryBlockerInTheRulesOrder() {
        // Eero is absent, has a visit at the same time, and doesn't take homes with a dog.
        VisitToFill dogHome = new VisitToFill(VISIT_ID, AINO, AINO, liisasVisit(Set.of(PetType.DOG)));
        DayContext day = day().absent(5).visit(5, 50, "10:30", 60, north(1)).build();

        assertThat(ranker.rank(dogHome, List.of(candidate(5, "Eero", 1, RestrictionType.NO_DOGS)), day))
                .singleElement().isInstanceOfSatisfying(Blocked.class, eero -> assertThat(eero.blockers())
                        .containsExactly(
                                Violation.of(CLEANER_ABSENT),
                                Violation.of(OVERLAP),
                                new Violation(PET_RESTRICTION, "Ei koirakohteita")));
    }

    @Test
    void theBlockersAreWhatScheduleRulesSaysForTheSameInput() {
        // One candidate per rule, and one who is free.
        VisitToFill dogHome = new VisitToFill(VISIT_ID, AINO, AINO, liisasVisit(Set.of(PetType.DOG)));
        List<Candidate> candidates = List.of(
                candidate(2, "Absent", 1),
                candidate(3, "Overlapping", 1),
                new Candidate(new CleanerSummary(4, "PartTime"),
                        new CleanerProfile(north(1), LocalTime.of(8, 0), LocalTime.of(11, 0), 300, Set.of())),
                new Candidate(new CleanerSummary(5, "Full"),
                        new CleanerProfile(north(1), LocalTime.of(7, 30), LocalTime.of(16, 30), 150, Set.of())),
                candidate(6, "NoDogs", 1, RestrictionType.NO_DOGS),
                candidate(7, "Free", 1));
        DayContext day = day()
                .absent(2)
                .visit(3, 50, "11:00", 60, north(1))
                .visit(5, 51, "13:30", 60, north(10))
                .build();

        List<CandidateEvaluation> ranked = ranker.rank(dogHome, candidates, day);

        assertThat(ranked).hasSize(candidates.size());
        for (Candidate candidate : candidates) {
            long id = candidate.cleaner().id();
            List<Violation> expected = RULES.check(candidate.profile(), dogHome.planned(),
                    day.visitsOf(id).stream().map(DayVisit::planned).toList(), day.absencesOf(id));
            CandidateEvaluation evaluation = ranked.stream()
                    .filter(each -> each.cleaner().id() == id).findFirst().orElseThrow();
            List<Violation> blockers = switch (evaluation) {
                case Eligible eligible -> List.of();
                case Blocked blocked -> blocked.blockers();
            };
            assertThat(blockers).as(candidate.cleaner().firstName()).isEqualTo(expected);
        }
        assertThat(names(ranked)).first().isEqualTo("Free");
    }

    // Fixtures

    /** Liisa's visit on Monday 10:00-12:00, open because Aino, its regular cleaner, is absent. */
    private static VisitToFill open() {
        return new VisitToFill(VISIT_ID, AINO, AINO, liisasVisit(Set.of()));
    }

    private static PlannedVisit liisasVisit(Set<PetType> pets) {
        return new PlannedVisit(MONDAY, LocalTime.of(10, 0), 120, CUSTOMER, pets);
    }

    /** A full-time cleaner (7:30-16:30, 450 minutes) living {@code homeKm} north of the customer. */
    private static Candidate candidate(long id, String firstName, double homeKm, RestrictionType... restrictions) {
        return new Candidate(new CleanerSummary(id, firstName), new CleanerProfile(north(homeKm), LocalTime.of(7, 30),
                LocalTime.of(16, 30), 450, Set.of(restrictions)));
    }

    private static GeoPoint north(double km) {
        return new GeoPoint(CUSTOMER.lat() + km / KM_PER_DEGREE_OF_LATITUDE, CUSTOMER.lon());
    }

    private static List<String> names(List<CandidateEvaluation> ranked) {
        return ranked.stream().map(evaluation -> evaluation.cleaner().firstName()).toList();
    }

    private static Eligible onlyEligible(List<CandidateEvaluation> ranked) {
        assertThat(ranked).singleElement().isInstanceOf(Eligible.class);
        return (Eligible) ranked.getFirst();
    }

    private static DayBuilder day() {
        return new DayBuilder();
    }

    /** Monday's visits and absences, and the visits at Liisa's before today, per cleaner. */
    private static final class DayBuilder {

        private final Map<Long, List<DayVisit>> visits = new HashMap<>();
        private final Map<Long, List<AbsencePeriod>> absences = new HashMap<>();
        private final Map<Long, Integer> pastVisits = new HashMap<>();

        DayBuilder visit(long cleanerId, long visitId, String start, int minutes, GeoPoint location) {
            visits.computeIfAbsent(cleanerId, id -> new ArrayList<>()).add(new DayVisit(visitId,
                    new PlannedVisit(MONDAY, LocalTime.parse(start), minutes, location, Set.of())));
            return this;
        }

        DayBuilder absent(long cleanerId) {
            absences.computeIfAbsent(cleanerId, id -> new ArrayList<>()).add(new AbsencePeriod(MONDAY, MONDAY));
            return this;
        }

        DayBuilder pastVisits(long cleanerId, int count) {
            pastVisits.put(cleanerId, count);
            return this;
        }

        DayContext build() {
            return new DayContext(visits, absences, pastVisits);
        }

    }

}
