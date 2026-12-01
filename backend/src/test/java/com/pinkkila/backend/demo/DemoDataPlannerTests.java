package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DemoDataPlannerTests {

    private static final ScheduleRules RULES = new ScheduleRules();

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);

    /** One "today" for each day of a week, so every scenario weekday and both weekend cases are covered. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-06"})
    void everyVisitOnEveryTemplateDayPassesTheScheduleRules(LocalDate today) {
        DemoData data = DemoDataPlanner.plan(today);
        LocalDate scenarioDate = DemoCalendar.scenarioDate(today);
        Map<TemplateDays.Day, List<TemplateDays.Placed>> days = TemplateDays.of(data, scenarioDate);

        assertThat(days.keySet()).containsExactlyInAnyOrderElementsOf(workingTemplateDays(data, scenarioDate));
        days.forEach((day, placed) -> {
            DemoCleaner cleaner = data.cleaners().get(day.cleanerKey());
            for (TemplateDays.Placed visit : placed) {
                List<PlannedVisit> others = new ArrayList<>(TemplateDays.visits(days, day.cleanerKey(), day.date()));
                others.remove(visit.visit());
                assertThat(RULES.check(cleaner.profile(), visit.visit(), others, List.of()))
                        .as("%s on %s, contract %s", cleaner.firstName(), day.date(), visit.contract())
                        .isEmpty();
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-02", "2026-12-05"})
    void everyFirstVisitDateIsAWeekdayInsideTheWindowAndTheFirstOccurrence(LocalDate today) {
        DemoData data = DemoDataPlanner.plan(today);
        LocalDate windowStart = DemoCalendar.windowStart(today);
        DayOfWeek scenarioWeekday = DemoCalendar.scenarioDate(today).getDayOfWeek();

        assertThat(data.contracts()).allSatisfy(contract -> {
            int stepDays = contract.frequency() == ContractFrequency.WEEKLY ? 7 : 14;
            assertThat(contract.firstVisitDate()).isAfterOrEqualTo(windowStart)
                    .isBefore(windowStart.plusDays(stepDays));
            assertThat(contract.firstVisitDate().getDayOfWeek()).isNotIn(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
            if (contract.frequency() == ContractFrequency.WEEKLY) {
                assertThat(contract.firstVisitDate().getDayOfWeek()).isNotEqualTo(scenarioWeekday);
            }
        });
    }

    @Test
    void theSameDateGivesTheSameData() {
        assertThat(DemoDataPlanner.plan(MONDAY)).isEqualTo(DemoDataPlanner.plan(MONDAY));
    }

    @Test
    void customerNamesAreUniqueAndStreetsObviouslyFictional() {
        DemoData data = DemoDataPlanner.plan(MONDAY);

        assertThat(data.customers()).extracting(customer -> customer.firstName() + " " + customer.lastName())
                .doesNotHaveDuplicates();
        assertThat(data.customers()).allSatisfy(customer ->
                assertThat(DemoTables.STREET_PREFIXES).anyMatch(customer.streetAddress()::startsWith));
    }

    /**
     * Every cleaner has visits on every template day except their days without regular customers. The hand-written
     * scenario day has everyone.
     */
    private static List<TemplateDays.Day> workingTemplateDays(DemoData data, LocalDate scenarioDate) {
        List<TemplateDays.Day> days = new ArrayList<>();
        for (DemoCleaner cleaner : data.cleaners()) {
            for (DayOfWeek weekday : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
                for (int parity : List.of(0, 1)) {
                    boolean scenarioDay = weekday == scenarioDate.getDayOfWeek() && parity == 0;
                    if (scenarioDay || !cleaner.daysWithoutRegularCustomers().contains(weekday)) {
                        days.add(new TemplateDays.Day(cleaner.key(),
                                DemoCalendar.templateDate(scenarioDate, weekday, parity)));
                    }
                }
            }
        }
        return days;
    }

}
