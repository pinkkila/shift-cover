package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.scheduling.SlotFinder.Slot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class SlotFinderTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDate WEDNESDAY = MONDAY.plusDays(2);
    private static final LocalDate THURSDAY = MONDAY.plusDays(3);
    private static final LocalDate FRIDAY = MONDAY.plusDays(4);
    private static final LocalDate SATURDAY = MONDAY.plusDays(5);
    private static final LocalDate NEXT_MONDAY = MONDAY.plusWeeks(1);
    private static final LocalDate NEXT_TUESDAY = TUESDAY.plusWeeks(1);

    /** Every visit is at the same address, so travel between two of them is the 10-minute buffer. */
    private static final GeoPoint KALLIO = new GeoPoint(60.1841, 24.9497);
    private static final CleanerProfile AINO = cleaner(LocalTime.of(8, 0), 450);

    /** Liisa's 90-minute visit on Monday at 12.45, off the grid, so it can't be anyone's suggestion by accident. */
    private static final DayVisit LIISA = visit(41, MONDAY, "12:45", 90);

    private final SlotFinder finder = new SlotFinder(new ScheduleRules());

    // The first day

    /** Never today, so no suggestion has already passed; and a weekend has no visits. */
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "2026-11-30, 2026-12-01", // Monday -> Tuesday
            "2026-12-03, 2026-12-04", // Thursday -> Friday
            "2026-12-04, 2026-12-07", // Friday -> Monday
            "2026-12-05, 2026-12-07", // Saturday -> Monday
            "2026-12-06, 2026-12-07"}) // Sunday -> Monday
    void theSearchStartsOnTheNextWeekdayAfterToday(LocalDate today, LocalDate firstDay) {
        assertThat(SlotFinder.firstDay(today)).isEqualTo(firstDay);
    }

    // Two a day, six in all

    @Test
    void aFreeWeekGivesTheMorningAndTheAfternoonOfEachDayUntilThereAreSix() {
        assertThat(finder.find(LIISA, AINO, calendar(List.of()), TUESDAY, 28)).containsExactly(
                slot(TUESDAY, "08:00"), slot(TUESDAY, "12:00"),
                slot(WEDNESDAY, "08:00"), slot(WEDNESDAY, "12:00"),
                slot(THURSDAY, "08:00"), slot(THURSDAY, "12:00"));
    }

    @Test
    void daysLimitsTheSearch() {
        assertThat(finder.find(LIISA, AINO, calendar(List.of()), TUESDAY, 1))
                .containsExactly(slot(TUESDAY, "08:00"), slot(TUESDAY, "12:00"));
    }

    // The rules decide which times are free

    @Test
    void aWeekendHasNoSlots() {
        assertThat(finder.find(LIISA, AINO, calendar(List.of()), FRIDAY, 28)).containsExactly(
                slot(FRIDAY, "08:00"), slot(FRIDAY, "12:00"),
                slot(NEXT_MONDAY, "08:00"), slot(NEXT_MONDAY, "12:00"),
                slot(NEXT_TUESDAY, "08:00"), slot(NEXT_TUESDAY, "12:00"));
    }

    /** The scenario on a weekend: "the next weekday" is the Monday when Aino is away. */
    @Test
    void onASaturdayWithAinoAbsentOnMondayTheFirstSlotIsOnTuesday() {
        CleanerCalendar absentOnMonday = calendar(List.of(), new AbsencePeriod(NEXT_MONDAY, NEXT_MONDAY));

        List<Slot> slots = finder.find(LIISA, AINO, absentOnMonday, SlotFinder.firstDay(SATURDAY), 28);

        assertThat(slots).extracting(Slot::date).doesNotContain(NEXT_MONDAY);
        assertThat(slots).first().isEqualTo(slot(NEXT_TUESDAY, "08:00"));
    }

    /** With 10 days, the open visits of a two-week absence would get no times at all. */
    @Test
    void aFourteenDayAbsenceStillGetsSlotsAfterItWithinTwentyEightDays() {
        LocalDate backAtWork = TUESDAY.plusDays(14);
        CleanerCalendar twoWeeksAway = calendar(List.of(), new AbsencePeriod(TUESDAY, backAtWork.minusDays(1)));

        assertThat(finder.find(LIISA, AINO, twoWeeksAway, TUESDAY, 10)).isEmpty();
        assertThat(finder.find(LIISA, AINO, twoWeeksAway, TUESDAY, 28)).first()
                .isEqualTo(slot(backAtWork, "08:00"));
    }

    /** 8.00-10.00, then 10 minutes of travel and the 30-minute break: 10.40 is free, and 11.00 is on the grid. */
    @Test
    void aBusyMorningPushesTheMorningSlotPastTheVisitItsTravelAndTheBreak() {
        CleanerCalendar busyMorning = calendar(List.of(visit(50, TUESDAY, "08:00", 120)));

        assertThat(finder.find(LIISA, AINO, busyMorning, TUESDAY, 1))
                .containsExactly(slot(TUESDAY, "11:00"), slot(TUESDAY, "12:00"));
    }

    /** 8.00-11.00, then travel and the break: 11.40 is free, which is no longer the morning. */
    @Test
    void aMorningBusyUntilElevenLeavesOnlyAnAfternoonSlot() {
        CleanerCalendar busyUntilEleven = calendar(List.of(visit(50, TUESDAY, "08:00", 180)));

        assertThat(finder.find(LIISA, AINO, busyUntilEleven, TUESDAY, 1)).containsExactly(slot(TUESDAY, "12:00"));
    }

    /** 120 minutes of visits, 10 of travel and Liisa's 90 make 220, over a 200-minute day. */
    @Test
    void aDayThatWouldGoOverTheDailyMaximumHasNoSlot() {
        CleanerProfile shortDays = cleaner(LocalTime.of(8, 0), 200);
        CleanerCalendar oneVisit = calendar(List.of(visit(50, TUESDAY, "08:00", 120)));

        assertThat(finder.find(LIISA, shortDays, oneVisit, TUESDAY, 2)).extracting(Slot::date)
                .containsOnly(WEDNESDAY);
    }

    @Test
    void theGridStartsOnTheFirstFullOrHalfHourOfTheWorkingDay() {
        CleanerProfile startsAtQuarterPastEight = cleaner(LocalTime.of(8, 15), 450);

        assertThat(finder.find(LIISA, startsAtQuarterPastEight, calendar(List.of()), TUESDAY, 1))
                .containsExactly(slot(TUESDAY, "08:30"), slot(TUESDAY, "12:00"));
    }

    // The visit itself

    /**
     * Liisa's visit is on Tuesday at 8.00 here. It doesn't block its own day, so 8.30 is free, but its own time would
     * be no move at all. The same time on another day is a real move.
     */
    @Test
    void theVisitsOwnTimeIsNeverSuggestedButTheSameTimeOnAnotherDayIs() {
        DayVisit liisaOnTuesday = visit(41, TUESDAY, "08:00", 90);

        assertThat(finder.find(liisaOnTuesday, AINO, calendar(List.of(liisaOnTuesday)), TUESDAY, 2))
                .containsExactly(slot(TUESDAY, "08:30"), slot(TUESDAY, "12:00"),
                        slot(WEDNESDAY, "08:00"), slot(WEDNESDAY, "12:00"));
    }

    private static CleanerProfile cleaner(LocalTime workStart, int maxMinutesPerDay) {
        return new CleanerProfile(KALLIO, workStart, LocalTime.of(17, 0), maxMinutesPerDay, Set.of());
    }

    private static DayVisit visit(long id, LocalDate date, String start, int minutes) {
        return new DayVisit(id, new PlannedVisit(date, LocalTime.parse(start), minutes, KALLIO, Set.of()));
    }

    private static CleanerCalendar calendar(List<DayVisit> visits, AbsencePeriod... absences) {
        return new CleanerCalendar(
                visits.stream().collect(Collectors.groupingBy(visit -> visit.planned().date())),
                List.of(absences));
    }

    private static Slot slot(LocalDate date, String start) {
        return new Slot(date, LocalTime.parse(start));
    }

}
