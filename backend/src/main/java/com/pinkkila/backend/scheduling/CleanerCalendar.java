package com.pinkkila.backend.scheduling;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * One cleaner's days for the slot finder: their non-cancelled visits by date, with the visits' IDs, and their
 * absences. A date missing from the map has no visits.
 */
public record CleanerCalendar(Map<LocalDate, List<DayVisit>> visitsByDate, List<AbsencePeriod> absences) {

    public CleanerCalendar {
        // Immutable copies, so the record really is immutable.
        visitsByDate = visitsByDate.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
        absences = List.copyOf(absences);
    }

    /**
     * The cleaner's visits on the date without the given one, as the rules take them. The visit being moved never
     * blocks its own day: it would otherwise overlap with itself.
     */
    public List<PlannedVisit> otherVisitsOn(LocalDate date, long visitId) {
        return visitsByDate.getOrDefault(date, List.of()).stream()
                .filter(visit -> visit.id() != visitId)
                .map(DayVisit::planned)
                .toList();
    }

}
