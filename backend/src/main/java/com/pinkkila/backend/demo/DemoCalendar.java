package com.pinkkila.backend.demo;

import java.time.LocalDate;

/** The demo's calendar rules. "Today" comes from the injected Clock; these functions only take dates. */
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

}
