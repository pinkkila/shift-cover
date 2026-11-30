package com.pinkkila.backend.demo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * The demo's calendar rules. "Today" comes from the injected Clock; these functions only take dates.
 *
 * <p>The schedule is a two-week template: week parity 0 is the scenario week and parity 1 the week after (or
 * before). A {@code BIWEEKLY} contract recurs on one weekday in one parity, a {@code WEEKLY} one in both.
 */
final class DemoCalendar {

    private DemoCalendar() {
    }

    /**
     * The day the board opens on and Aino's scenario takes place: today on a weekday, otherwise the next Monday.
     * Weekends have no visits, so a reviewer on a Saturday still gets a full day to try.
     */
    static LocalDate scenarioDate(LocalDate today) {
        return switch (today.getDayOfWeek()) {
            case SATURDAY -> today.plusDays(2);
            case SUNDAY -> today.plusDays(1);
            default -> today;
        };
    }

    /** Visits are generated from six weeks back: the history the ranker uses. */
    static LocalDate windowStart(LocalDate today) {
        return today.minusWeeks(6);
    }

    /** ... to four weeks ahead, both inclusive. */
    static LocalDate windowEnd(LocalDate today) {
        return today.plusWeeks(4);
    }

    /** 0 in the scenario week and every second week from it, 1 in the weeks between. */
    static int parity(LocalDate date, LocalDate scenarioDate) {
        long weeks = ChronoUnit.WEEKS.between(scenarioDate.with(DayOfWeek.MONDAY), date.with(DayOfWeek.MONDAY));
        return (int) Math.floorMod(weeks, 2);
    }

    /** The date of a template day in the scenario fortnight: the scenario week for parity 0, the next for 1. */
    static LocalDate templateDate(LocalDate scenarioDate, DayOfWeek weekday, int parity) {
        return scenarioDate.with(DayOfWeek.MONDAY).plusDays(weekday.getValue() - 1 + 7L * parity);
    }

    /**
     * The first date on or after {@code windowStart} in the series that repeats every {@code stepDays} days through
     * {@code date}.
     */
    static LocalDate firstOccurrence(LocalDate date, int stepDays, LocalDate windowStart) {
        long steps = Math.floorDiv(ChronoUnit.DAYS.between(windowStart, date), stepDays);
        return date.minusDays(steps * stepDays);
    }

}
