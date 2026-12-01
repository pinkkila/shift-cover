package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Turns the planned contracts into visits across the window, then gives some past visits to another cleaner: the
 * history behind the ranker's "Käynyt asiakkaalla" reason. Pure, like {@link DemoDataPlanner}, which passes in
 * its seeded random generator so that the whole plan stays deterministic.
 */
final class DemoVisitPlanner {

    /** The share of past visits done by a substitute, so cleaners other than the regular one have history too. */
    private static final double SUBSTITUTE_SHARE = 0.05;
    /** Its own instance, never the bean, as in {@link DemoDataPlanner}. */
    private static final ScheduleRules RULES = new ScheduleRules();

    /** One cleaner's actual day. */
    private record CleanerDay(int cleanerKey, LocalDate date) {
    }

    private final List<DemoCustomer> customers;
    private final LocalDate today;
    private final LocalDate scenarioDate;
    private final Random random;
    private final List<DemoVisit> visits = new ArrayList<>();
    /** Indexes into {@code visits}, per cleaner and date. */
    private final Map<CleanerDay, List<Integer>> days = new HashMap<>();

    private DemoVisitPlanner(List<DemoCustomer> customers, LocalDate today, Random random) {
        this.customers = customers;
        this.today = today;
        this.scenarioDate = DemoCalendar.scenarioDate(today);
        this.random = random;
    }

    /**
     * @param historyContractKey the contract of scenario visit 1, which gets the fixed history instead of random
     */
    static List<DemoVisit> plan(List<DemoCustomer> customers, List<DemoContract> contracts, LocalDate today,
                                Random random, int historyContractKey) {
        DemoVisitPlanner planner = new DemoVisitPlanner(customers, today, random);
        planner.addAllOccurrences(contracts);
        planner.addFixedHistory(historyContractKey);
        planner.addRandomHistory(historyContractKey);
        return List.copyOf(planner.visits);
    }

    /** Every occurrence from the first visit date to the end of the window, by the regular cleaner. */
    private void addAllOccurrences(List<DemoContract> contracts) {
        LocalDate windowEnd = DemoCalendar.windowEnd(today);
        for (DemoContract contract : contracts) {
            int stepDays = contract.frequency() == ContractFrequency.WEEKLY ? 7 : 14;
            for (LocalDate date = contract.firstVisitDate(); !date.isAfter(windowEnd); date = date.plusDays(stepDays)) {
                visits.add(new DemoVisit(contract.key(), contract.customerKey(), contract.cleanerKey(),
                        contract.cleanerKey(), date, contract.startTime(), contract.durationMinutes()));
                day(contract.cleanerKey(), date).add(visits.size() - 1);
            }
        }
    }

    /** Bea did Liisa's visits on the dates {@link ScenarioDay} names. Those days are written to fit. */
    private void addFixedHistory(int contractKey) {
        for (int weeksBack : ScenarioDay.HISTORY_WEEKS_BACK) {
            LocalDate date = scenarioDate.minusWeeks(weeksBack);
            int index = indexOf(contractKey, date);
            if (!fits(index, ScenarioDay.HISTORY_CLEANER)) {
                throw new IllegalStateException("The fixed history doesn't fit on " + date);
            }
            reassign(index, ScenarioDay.HISTORY_CLEANER);
        }
    }

    /**
     * Offers past visits, in a random order, to the other cleaners in a random order, until 5 % of them have been
     * taken. A cleaner takes a visit only if their actual day still passes {@link ScheduleRules} with it. Most
     * offers don't fit (the days are about 73 % full), which is why this counts successes instead of offering a
     * fixed share.
     */
    private void addRandomHistory(int fixedHistoryContractKey) {
        List<Integer> pastVisits = new ArrayList<>();
        for (int index = 0; index < visits.size(); index++) {
            DemoVisit visit = visits.get(index);
            if (visit.date().isBefore(today) && visit.contractKey() != fixedHistoryContractKey) {
                pastVisits.add(index);
            }
        }
        Collections.shuffle(pastVisits, random);
        int target = (int) Math.round(SUBSTITUTE_SHARE * pastVisits.size());
        int taken = 0;
        for (int index : pastVisits) {
            if (taken == target) {
                return;
            }
            int regularCleanerKey = visits.get(index).regularCleanerKey();
            List<DemoCleaner> candidates = new ArrayList<>(DemoTables.CLEANERS);
            candidates.removeIf(cleaner -> cleaner.key() == regularCleanerKey);
            Collections.shuffle(candidates, random);
            for (DemoCleaner candidate : candidates) {
                if (fits(index, candidate.key())) {
                    reassign(index, candidate.key());
                    taken++;
                    break;
                }
            }
        }
    }

    private boolean fits(int index, int cleanerKey) {
        DemoVisit visit = visits.get(index);
        List<PlannedVisit> others = day(cleanerKey, visit.date()).stream()
                .filter(other -> other != index)
                .map(other -> planned(visits.get(other)))
                .toList();
        return RULES.check(DemoTables.CLEANERS.get(cleanerKey).profile(), planned(visit), others, List.of())
                .isEmpty();
    }

    private void reassign(int index, int cleanerKey) {
        DemoVisit visit = visits.get(index);
        day(visit.assignedCleanerKey(), visit.date()).remove(Integer.valueOf(index));
        day(cleanerKey, visit.date()).add(index);
        visits.set(index, visit.withAssignedCleanerKey(cleanerKey));
    }

    private int indexOf(int contractKey, LocalDate date) {
        for (int index = 0; index < visits.size(); index++) {
            if (visits.get(index).contractKey() == contractKey && visits.get(index).date().equals(date)) {
                return index;
            }
        }
        throw new IllegalStateException("No visit of contract " + contractKey + " on " + date);
    }

    private PlannedVisit planned(DemoVisit visit) {
        DemoCustomer customer = customers.get(visit.customerKey());
        return new PlannedVisit(visit.date(), visit.startTime(), visit.durationMinutes(), customer.location(),
                customer.pets());
    }

    private List<Integer> day(int cleanerKey, LocalDate date) {
        return days.computeIfAbsent(new CleanerDay(cleanerKey, date), key -> new ArrayList<>());
    }

}
