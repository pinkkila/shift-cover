package com.pinkkila.backend.demo;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Guards the hand-written tables against typos before the generator builds on them. */
class DemoTablesTests {

    @Test
    void sevenCleanersFiveFullTimeAndTwoPartTimeWithinTheWorkingDay() {
        assertThat(DemoTables.CLEANERS).hasSize(7);
        assertThat(DemoTables.CLEANERS).extracting(DemoCleaner::maxMinutesPerDay)
                .containsExactlyInAnyOrder(450, 450, 450, 450, 450, 300, 300);
        assertThat(DemoTables.CLEANERS).allSatisfy(cleaner -> {
            assertThat(cleaner.key()).isEqualTo(DemoTables.CLEANERS.indexOf(cleaner));
            assertThat(cleaner.workStart()).isAfterOrEqualTo(LocalTime.of(8, 0));
            assertThat(cleaner.workEnd()).isBeforeOrEqualTo(LocalTime.of(17, 0));
            assertThat(cleaner.workStart().plusMinutes(cleaner.maxMinutesPerDay()))
                    .isBeforeOrEqualTo(cleaner.workEnd());
            assertThat(cleaner.customerAreas()).contains(cleaner.homeArea());
        });
        assertThat(DemoTables.CLEANERS.getFirst().firstName()).isEqualTo("Aino");
        assertThat(DemoTables.CLEANERS.getFirst().maxMinutesPerDay()).isEqualTo(450);
    }

    @Test
    void fullTimersHaveOneWeekdayWithoutRegularCustomersPartTimersTwoAndEveryWeekdayHasSomeone() {
        assertThat(DemoTables.CLEANERS).allSatisfy(cleaner -> assertThat(cleaner.daysWithoutRegularCustomers())
                .as(cleaner.firstName())
                .hasSize(cleaner.isFullTime() ? 1 : 2)
                .allSatisfy(day -> assertThat(day.getValue()).isLessThanOrEqualTo(DayOfWeek.FRIDAY.getValue())));
        // So that on any weekday someone has room for tuuraus.
        assertThat(DemoTables.CLEANERS.stream().flatMap(cleaner -> cleaner.daysWithoutRegularCustomers().stream()))
                .containsAll(List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY));
    }

    @Test
    void theCleanersFirstNamesAreUnique() {
        // ScenarioQuery finds the scenario cleaner by first name, because the IDs change with every reset.
        assertThat(DemoTables.CLEANERS).extracting(DemoCleaner::firstName).doesNotHaveDuplicates();
    }

    @Test
    void thePostalAreasAreInTheCapitalRegion() {
        assertThat(DemoTables.POSTAL_AREAS).extracting(PostalArea::code).doesNotHaveDuplicates();
        assertThat(DemoTables.POSTAL_AREAS).allSatisfy(area -> {
            assertThat(area.code()).matches("[0-9]{5}");
            assertThat(area.city()).isIn("Helsinki", "Espoo", "Vantaa");
            // Catches a swapped or mistyped coordinate.
            assertThat(area.centre().lat()).isBetween(60.10, 60.35);
            assertThat(area.centre().lon()).isBetween(24.60, 25.25);
        });
    }

    @Test
    void customerNamesNeverMatchACleanersName() {
        assertThat(DemoTables.FIRST_NAMES).doesNotHaveDuplicates()
                .doesNotContainAnyElementsOf(DemoTables.CLEANERS.stream().map(DemoCleaner::firstName).toList());
        assertThat(DemoTables.LAST_NAMES).doesNotHaveDuplicates()
                .doesNotContainAnyElementsOf(DemoTables.CLEANERS.stream().map(DemoCleaner::lastName).toList());
    }

}
