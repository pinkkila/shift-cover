package com.pinkkila.backend.demo;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DemoCalendarTests {

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
            "Monday,    2026-11-30, 2026-11-30",
            "Tuesday,   2026-12-01, 2026-12-01",
            "Wednesday, 2026-12-02, 2026-12-02",
            "Thursday,  2026-12-03, 2026-12-03",
            "Friday,    2026-12-04, 2026-12-04",
            "Saturday,  2026-12-05, 2026-12-07",
            "Sunday,    2026-12-06, 2026-12-07"})
    void theScenarioDateIsTodayOnAWeekdayAndOtherwiseTheNextMonday(String weekday, LocalDate today,
                                                                     LocalDate scenarioDate) {
        assertThat(DemoCalendar.scenarioDate(today)).isEqualTo(scenarioDate);
    }

    @ParameterizedTest(name = "{0}: parity {1}")
    @CsvSource({
            "2026-11-30, 0", // The scenario week (scenario date Wednesday 2.12.).
            "2026-12-06, 0",
            "2026-12-07, 1", // The next week.
            "2026-11-29, 1", // The week before.
            "2026-11-16, 0", // Two weeks before.
            "2026-10-26, 1"})
    void theWeekParityCountsWeeksFromTheScenarioWeek(LocalDate date, int parity) {
        assertThat(DemoCalendar.parity(date, LocalDate.of(2026, 12, 2))).isEqualTo(parity);
    }

    @ParameterizedTest(name = "every {1} days through {0}, from 19.10.: {2}")
    @CsvSource({
            "2026-11-30, 14, 2026-10-19", // Exactly six weeks back: the window's first day.
            "2026-12-07, 14, 2026-10-26",
            "2026-12-07, 7,  2026-10-19",
            "2026-12-04, 7,  2026-10-23"})
    void theFirstOccurrenceIsTheFirstDateOnOrAfterTheWindowStart(LocalDate date, int stepDays, LocalDate first) {
        assertThat(DemoCalendar.firstOccurrence(date, stepDays, LocalDate.of(2026, 10, 19))).isEqualTo(first);
    }

}
