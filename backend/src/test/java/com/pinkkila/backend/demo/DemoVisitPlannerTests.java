package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class DemoVisitPlannerTests {

    private static final ScheduleRules RULES = new ScheduleRules();

    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-02", "2026-12-05"})
    void everyContractRecursEveryWeekOrEveryOtherWeekThroughTheWholeWindow(LocalDate today) {
        DemoData data = DemoDataPlanner.plan(today);
        LocalDate windowEnd = DemoCalendar.windowEnd(today);
        Map<Integer, List<DemoVisit>> visitsByContract = data.visits().stream()
                .collect(Collectors.groupingBy(DemoVisit::contractKey));

        assertThat(visitsByContract).hasSameSizeAs(data.contracts());
        for (DemoContract contract : data.contracts()) {
            int stepDays = contract.frequency() == ContractFrequency.WEEKLY ? 7 : 14;
            List<LocalDate> dates = visitsByContract.get(contract.key()).stream()
                    .map(DemoVisit::date).sorted().toList();

            assertThat(dates.getFirst()).isEqualTo(contract.firstVisitDate());
            for (int i = 1; i < dates.size(); i++) {
                assertThat(ChronoUnit.DAYS.between(dates.get(i - 1), dates.get(i))).isEqualTo(stepDays);
            }
            assertThat(dates.getLast()).isBeforeOrEqualTo(windowEnd);
            assertThat(dates.getLast().plusDays(stepDays)).isAfter(windowEnd);
            assertThat(visitsByContract.get(contract.key())).allSatisfy(visit -> {
                assertThat(visit.customerKey()).isEqualTo(contract.customerKey());
                assertThat(visit.regularCleanerKey()).isEqualTo(contract.cleanerKey());
                assertThat(visit.startTime()).isEqualTo(contract.startTime());
                assertThat(visit.durationMinutes()).isEqualTo(contract.durationMinutes());
            });
        }
    }

    /** Including the past visits a substitute took over: each must fit that substitute's actual day. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-06"})
    void everyVisitPassesTheRulesOnItsAssignedCleanersActualDay(LocalDate today) {
        DemoData data = DemoDataPlanner.plan(today);
        Map<List<Object>, List<DemoVisit>> days = data.visits().stream()
                .collect(Collectors.groupingBy(visit -> List.of(visit.assignedCleanerKey(), visit.date())));

        days.values().forEach(day -> {
            DemoCleaner cleaner = data.cleaners().get(day.getFirst().assignedCleanerKey());
            for (DemoVisit visit : day) {
                List<PlannedVisit> others = day.stream().filter(other -> other != visit)
                        .map(other -> planned(data, other)).toList();
                assertThat(RULES.check(cleaner.profile(), planned(data, visit), others, List.of()))
                        .as("%s on %s, contract %d", cleaner.firstName(), visit.date(), visit.contractKey())
                        .isEmpty();
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-06"})
    void aboutFivePercentOfPastVisitsWereDoneByASubstituteAndNoneFromTodayOn(LocalDate today) {
        DemoData data = DemoDataPlanner.plan(today);
        List<DemoVisit> past = data.visits().stream().filter(visit -> visit.date().isBefore(today)).toList();
        long bySubstitute = past.stream()
                .filter(visit -> visit.assignedCleanerKey() != visit.regularCleanerKey()).count();

        assertThat((double) bySubstitute / past.size()).isBetween(0.04, 0.07);
        assertThat(data.visits()).filteredOn(visit -> !visit.date().isBefore(today))
                .allSatisfy(visit -> assertThat(visit.assignedCleanerKey()).isEqualTo(visit.regularCleanerKey()));
    }

    private static PlannedVisit planned(DemoData data, DemoVisit visit) {
        DemoCustomer customer = data.customers().get(visit.customerKey());
        return new PlannedVisit(visit.date(), visit.startTime(), visit.durationMinutes(), customer.location(),
                customer.pets());
    }

}
