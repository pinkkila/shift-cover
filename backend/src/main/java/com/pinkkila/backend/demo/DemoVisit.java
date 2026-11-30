package com.pinkkila.backend.demo;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * One occurrence of a contract in the generated data. A past visit may have been done by another cleaner than the
 * regular one: that history is what the ranker's "Käynyt asiakkaalla" reason counts.
 */
record DemoVisit(
        int contractKey,
        int customerKey,
        int assignedCleanerKey,
        int regularCleanerKey,
        LocalDate date,
        LocalTime startTime,
        int durationMinutes) {

    DemoVisit withAssignedCleanerKey(int cleanerKey) {
        return new DemoVisit(contractKey, customerKey, cleanerKey, regularCleanerKey, date, startTime,
                durationMinutes);
    }

}
