package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.scheduling.PlannedVisit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rebuilds the two-week template from planned data, independently of the planner's own bookkeeping, so the tests
 * re-check what the planner produced.
 */
final class TemplateDays {

    record Day(int cleanerKey, LocalDate date) {
    }

    record Placed(DemoContract contract, PlannedVisit visit) {
    }

    private TemplateDays() {
    }

    /** Each cleaner's visits on each of the ten template days, in time order. */
    static Map<Day, List<Placed>> of(DemoData data, LocalDate scenarioDate) {
        Map<Day, List<Placed>> days = new HashMap<>();
        for (DemoContract contract : data.contracts()) {
            DemoCustomer customer = data.customers().get(contract.customerKey());
            List<Integer> parities = contract.frequency() == ContractFrequency.WEEKLY
                    ? List.of(0, 1)
                    : List.of(DemoCalendar.parity(contract.firstVisitDate(), scenarioDate));
            for (int parity : parities) {
                LocalDate date = DemoCalendar.templateDate(scenarioDate, contract.firstVisitDate().getDayOfWeek(),
                        parity);
                PlannedVisit visit = new PlannedVisit(date, contract.startTime(), contract.durationMinutes(),
                        customer.location(), customer.pets());
                days.computeIfAbsent(new Day(contract.cleanerKey(), date), key -> new ArrayList<>())
                        .add(new Placed(contract, visit));
            }
        }
        days.values().forEach(day -> day.sort(Comparator.comparing(placed -> placed.visit().start())));
        return days;
    }

    /** The cleaner's visits on the date, or none. */
    static List<PlannedVisit> visits(Map<Day, List<Placed>> days, int cleanerKey, LocalDate date) {
        return days.getOrDefault(new Day(cleanerKey, date), List.of()).stream().map(Placed::visit).toList();
    }

}
