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

}
