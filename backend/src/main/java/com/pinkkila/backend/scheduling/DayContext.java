package com.pinkkila.backend.scheduling;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Everything about the visit's day that the ranker needs, loaded with a fixed number of queries: every cleaner's
 * non-cancelled visits that day, the absences that cover the day, and per cleaner their non-cancelled visits at this
 * customer before today. A cleaner missing from a map has none.
 */
public record DayContext(
        Map<Long, List<DayVisit>> visitsByCleaner,
        Map<Long, List<AbsencePeriod>> absencesByCleaner,
        Map<Long, Integer> pastVisitsAtCustomer) {

    public DayContext {
        // Immutable copies, so the record really is immutable.
        visitsByCleaner = visitsByCleaner.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
        absencesByCleaner = absencesByCleaner.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
        pastVisitsAtCustomer = Map.copyOf(pastVisitsAtCustomer);
    }

    public List<DayVisit> visitsOf(long cleanerId) {
        return visitsByCleaner.getOrDefault(cleanerId, List.of());
    }

    public List<AbsencePeriod> absencesOf(long cleanerId) {
        return absencesByCleaner.getOrDefault(cleanerId, List.of());
    }

    public int pastVisitsOf(long cleanerId) {
        return pastVisitsAtCustomer.getOrDefault(cleanerId, 0);
    }

}
