package com.pinkkila.backend.scheduling;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Finds free times to move a visit to, for its vakiosiivooja: a move always puts the visit back on them. Pure:
 * everything comes in as arguments. Every candidate goes through the same {@link ScheduleRules} that the move checks,
 * so a suggested time is never refused for a rule (apart from a change made in between, which the version check
 * catches).
 *
 * <p>At most two times a day, the earliest before 12.00 and the earliest from 12.00 on, the days in order, six in
 * all. The six earliest starts on a 30-minute grid would often all fall on one morning; this way the customer gets a
 * choice of days, and of morning or afternoon.
 */
public class SlotFinder {

    /** A time the visit could be moved to. */
    public record Slot(LocalDate date, LocalTime start) {
    }

    private static final int SLOTS = 6;
    private static final int GRID_MINUTES = 30;

    private final ScheduleRules rules;

    public SlotFinder(ScheduleRules rules) {
        this.rules = rules;
    }

    /**
     * The first day to search: the next weekday after today. Never today itself, so a suggestion has never already
     * passed, and on a Friday or a weekend the next Monday.
     */
    public static LocalDate firstDay(LocalDate today) {
        LocalDate next = today.plusDays(1);
        return switch (next.getDayOfWeek()) {
            case SATURDAY -> next.plusDays(2);
            case SUNDAY -> next.plusDays(1);
            default -> next;
        };
    }

    /**
     * @param visit          the visit to move, at its current date and time: it is left out of its cleaner's day, and
     *                       its own time is never suggested, because moving there would change nothing
     * @param regularCleaner the visit's vakiosiivooja, who has it at the new time
     * @param calendar       the vakiosiivooja's visits and absences on the days searched
     * @param fromDate       the first day to search, usually {@link #firstDay}
     * @param days           how many days to search, from {@code fromDate} on
     * @return at most six slots, in time order
     */
    public List<Slot> find(DayVisit visit, CleanerProfile regularCleaner, CleanerCalendar calendar,
                           LocalDate fromDate, int days) {
        List<LocalTime> grid = grid(regularCleaner, visit.planned().durationMinutes());
        List<Slot> slots = new ArrayList<>();
        for (LocalDate date = fromDate; date.isBefore(fromDate.plusDays(days)); date = date.plusDays(1)) {
            slots.addAll(slotsOn(date, grid, visit, regularCleaner, calendar));
            if (slots.size() >= SLOTS) {
                return List.copyOf(slots.subList(0, SLOTS));
            }
        }
        return List.copyOf(slots);
    }

    /** The day's earliest free start before 12.00 and its earliest free start from 12.00 on, as far as there are. */
    private List<Slot> slotsOn(LocalDate date, List<LocalTime> grid, DayVisit visit, CleanerProfile cleaner,
                               CleanerCalendar calendar) {
        PlannedVisit current = visit.planned();
        List<PlannedVisit> others = calendar.otherVisitsOn(date, visit.id());
        List<LocalTime> free = grid.stream()
                .filter(start -> !(date.equals(current.date()) && start.equals(current.start())))
                .filter(start -> rules.check(cleaner, current.movedTo(date, start), others, calendar.absences())
                        .isEmpty())
                .toList();
        Optional<LocalTime> morning = free.stream().filter(start -> start.isBefore(LocalTime.NOON)).findFirst();
        Optional<LocalTime> afternoon = free.stream().filter(start -> !start.isBefore(LocalTime.NOON)).findFirst();
        return Stream.of(morning, afternoon)
                .flatMap(Optional::stream)
                .map(start -> new Slot(date, start))
                .toList();
    }

    /**
     * The candidate starts: every full and half hour from the first one at or after the working day's start, as long
     * as the visit would end by the working day's end. The rules check the working hours again anyway.
     */
    private static List<LocalTime> grid(CleanerProfile cleaner, int durationMinutes) {
        int workStart = cleaner.workStart().toSecondOfDay() / 60;
        int workEnd = cleaner.workEnd().toSecondOfDay() / 60;
        List<LocalTime> starts = new ArrayList<>();
        for (int minute = Math.ceilDiv(workStart, GRID_MINUTES) * GRID_MINUTES;
             minute + durationMinutes <= workEnd;
             minute += GRID_MINUTES) {
            starts.add(LocalTime.MIDNIGHT.plusMinutes(minute));
        }
        return starts;
    }

}
