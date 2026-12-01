package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.PetType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static com.pinkkila.backend.scheduling.ViolationCode.CLEANER_ABSENT;
import static com.pinkkila.backend.scheduling.ViolationCode.MAX_MINUTES_EXCEEDED;
import static com.pinkkila.backend.scheduling.ViolationCode.OUTSIDE_WORKING_HOURS;
import static com.pinkkila.backend.scheduling.ViolationCode.OVERLAP;
import static com.pinkkila.backend.scheduling.ViolationCode.PET_RESTRICTION;
import static org.assertj.core.api.Assertions.assertThat;

class ScheduleRulesTests {

    private static final ScheduleRules RULES = new ScheduleRules();

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 12, 5);

    // Travel times (see TravelTimeTests): 10 minutes within HERE, 45 minutes between HERE and THERE.
    private static final GeoPoint HERE = new GeoPoint(60.17, 24.93);
    private static final GeoPoint THERE = new GeoPoint(60.27, 24.93);
    // 357 minutes from HERE.
    private static final GeoPoint FAR_AWAY = new GeoPoint(61.17, 24.93);

    @Test
    void aVisitThatBreaksNoRuleIsAllowed() {
        assertThat(RULES.check(cleaner(), visit("10:00", 120, HERE), List.of(), List.of())).isEmpty();
    }

    // OVERLAP

    @ParameterizedTest(name = "starting at {0} after a visit that ends at 12:00, 45 min away: overlap = {1}")
    @CsvSource({"13:15, false", "13:14, true", "12:45, true"})
    void aVisitAfterAnotherNeedsTheTravelTimeAndTheBreakInBetween(String start, boolean overlap) {
        // 12:00 + 45 min of travel + the 30-minute break = 13:15. At 12:45 the travel alone would fit.
        PlannedVisit earlier = visit("10:00", 120, HERE);

        assertThat(codes(cleaner(), visit(start, 60, THERE), List.of(earlier)))
                .isEqualTo(overlap ? List.of(OVERLAP) : List.of());
    }

    @ParameterizedTest(name = "60 min starting at {0} before a visit at 14:00, 45 min away: overlap = {1}")
    @CsvSource({"11:45, false", "11:46, true", "12:15, true"})
    void aVisitBeforeAnotherNeedsTheTravelTimeAndTheBreakInBetween(String start, boolean overlap) {
        PlannedVisit later = visit("14:00", 60, HERE);

        assertThat(codes(cleaner(), visit(start, 60, THERE), List.of(later)))
                .isEqualTo(overlap ? List.of(OVERLAP) : List.of());
    }

    // OUTSIDE_WORKING_HOURS (the cleaner works 08:00-16:00)

    @ParameterizedTest(name = "{1} min starting at {0}: outside = {2}")
    @CsvSource({"08:00, 60, false", "07:59, 60, true", "15:00, 60, false", "15:01, 60, true"})
    void aVisitMustFitTheWorkingHours(String start, int minutes, boolean outside) {
        assertThat(codes(cleaner(), visit(start, minutes, HERE), List.of()))
                .isEqualTo(outside ? List.of(OUTSIDE_WORKING_HOURS) : List.of());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-05", "2026-12-06"})
    void weekendsAreOutsideTheWorkingHours(LocalDate weekendDay) {
        PlannedVisit proposed = new PlannedVisit(weekendDay, LocalTime.of(10, 0), 60, HERE, Set.of());

        assertThat(codes(cleaner(), proposed, List.of())).containsExactly(OUTSIDE_WORKING_HOURS);
    }

    @Test
    void aVisitRunningPastMidnightIsOutsideTheWorkingHours() {
        // With LocalTime arithmetic, 23:00 + 2 h would wrap around to 01:00, "before" the end of the working day.
        assertThat(codes(cleaner(), visit("23:00", 120, HERE), List.of())).containsExactly(OUTSIDE_WORKING_HOURS);
    }

    // MAX_MINUTES_EXCEEDED

    @ParameterizedTest(name = "maxMinutesPerDay {0}: exceeded = {1}")
    @CsvSource({"420, false", "419, true"})
    void theWorkingTimeCountsTheTravelBetweenVisitsButNotFromHomeOrTheBreaks(int maxMinutesPerDay,
                                                                              boolean exceeded) {
        // 120 + 90 + 90 + 90 = 390 visit minutes, plus 3 × 10 minutes of travel between the visits = 420. The three
        // 30-minute breaks would make it 510. Home is 357 minutes away: if the trips from and back home counted, no
        // limit here would be enough.
        CleanerProfile cleaner = new CleanerProfile(FAR_AWAY, LocalTime.of(8, 0), LocalTime.of(17, 0),
                maxMinutesPerDay, Set.of());
        List<PlannedVisit> others = List.of(visit("08:00", 120, HERE), visit("10:40", 90, HERE),
                visit("12:50", 90, HERE));

        assertThat(codes(cleaner, visit("15:00", 90, HERE), others))
                .isEqualTo(exceeded ? List.of(MAX_MINUTES_EXCEEDED) : List.of());
    }

    @Test
    void theTravelIsCountedBetweenVisitsInTimeOrder() {
        // In time order: HERE 08:00, THERE 10:15, THERE 11:55. 3 × 60 visit minutes + 45 + 10 travel = 235.
        // In the order given (THERE, HERE, THERE), the travel would be 45 + 45 and the total 270.
        CleanerProfile cleaner = new CleanerProfile(HERE, LocalTime.of(8, 0), LocalTime.of(16, 0), 235, Set.of());
        List<PlannedVisit> others = List.of(visit("10:15", 60, THERE), visit("08:00", 60, HERE));

        assertThat(codes(cleaner, visit("11:55", 60, THERE), others)).isEmpty();
    }

    // CLEANER_ABSENT

    @ParameterizedTest(name = "absence {0} - {1} on Mon 30.11.: absent = {2}")
    @CsvSource({
            "2026-11-30, 2026-11-30, true",
            "2026-11-27, 2026-11-30, true",
            "2026-11-30, 2026-12-04, true",
            "2026-11-23, 2026-11-29, false",
            "2026-12-01, 2026-12-02, false"})
    void anAbsenceThatCoversTheDateBlocksTheCleaner(LocalDate start, LocalDate end, boolean absent) {
        List<Violation> violations = RULES.check(cleaner(), visit("10:00", 60, HERE), List.of(),
                List.of(new AbsencePeriod(start, end)));

        assertThat(violations).isEqualTo(absent ? List.of(Violation.of(CLEANER_ABSENT)) : List.of());
    }

    // PET_RESTRICTION

    @ParameterizedTest
    @CsvSource({"NO_DOGS, DOG, Ei koirakohteita", "NO_CATS, CAT, Ei kissakohteita"})
    void aRestrictionBlocksAHomeWithThatPet(RestrictionType restriction, PetType pet, String message) {
        PlannedVisit proposed = new PlannedVisit(MONDAY, LocalTime.of(10, 0), 60, HERE, Set.of(pet));

        assertThat(RULES.check(cleaner(restriction), proposed, List.of(), List.of()))
                .containsExactly(new Violation(PET_RESTRICTION, message));
    }

    @Test
    void aCatRestrictionAllowsAHomeWithADog() {
        PlannedVisit proposed = new PlannedVisit(MONDAY, LocalTime.of(10, 0), 60, HERE, Set.of(PetType.DOG));

        assertThat(RULES.check(cleaner(RestrictionType.NO_CATS), proposed, List.of(), List.of())).isEmpty();
    }

    // Order

    @Test
    void severalViolationsComeInAFixedOrder() {
        // Breaks every rule: absent, overlapping, on a Saturday, over 60 minutes, and both restrictions (given in
        // reverse order, in a set without an order).
        CleanerProfile cleaner = new CleanerProfile(HERE, LocalTime.of(8, 0), LocalTime.of(16, 0), 60,
                Set.of(RestrictionType.NO_CATS, RestrictionType.NO_DOGS));
        PlannedVisit other = new PlannedVisit(SATURDAY, LocalTime.of(10, 0), 60, HERE, Set.of());
        PlannedVisit proposed = new PlannedVisit(SATURDAY, LocalTime.of(10, 30), 60, HERE,
                Set.of(PetType.CAT, PetType.DOG));

        assertThat(RULES.check(cleaner, proposed, List.of(other),
                List.of(new AbsencePeriod(SATURDAY, SATURDAY)))).containsExactly(
                new Violation(CLEANER_ABSENT, "Poissa"),
                new Violation(OVERLAP, "Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)"),
                new Violation(OUTSIDE_WORKING_HOURS, "Työajan ulkopuolella"),
                new Violation(MAX_MINUTES_EXCEEDED, "Päivän enimmäistyöaika ylittyisi"),
                new Violation(PET_RESTRICTION, "Ei koirakohteita"),
                new Violation(PET_RESTRICTION, "Ei kissakohteita"));
    }

    /** Works 08:00-16:00, at most 450 minutes a day, and lives at HERE. */
    private static CleanerProfile cleaner(RestrictionType... restrictions) {
        return new CleanerProfile(HERE, LocalTime.of(8, 0), LocalTime.of(16, 0), 450, Set.of(restrictions));
    }

    /** On Monday, in a home without pets. */
    private static PlannedVisit visit(String start, int minutes, GeoPoint location) {
        return new PlannedVisit(MONDAY, LocalTime.parse(start), minutes, location, Set.of());
    }

    private static List<ViolationCode> codes(CleanerProfile cleaner, PlannedVisit proposed,
                                             List<PlannedVisit> others) {
        return RULES.check(cleaner, proposed, others, List.of()).stream().map(Violation::code).toList();
    }

}
