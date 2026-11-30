package com.pinkkila.backend.cleaner;

import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.MappedCollection;

import java.time.LocalTime;
import java.util.Set;

/**
 * A cleaner and their work restrictions. The working hours apply Monday to Friday, and {@code maxMinutesPerDay}
 * counts visit minutes plus the travel between visits.
 */
public record Cleaner(
        @Id @Nullable Long id,
        String firstName,
        String lastName,
        double homeLat,
        double homeLon,
        LocalTime workStart,
        LocalTime workEnd,
        int maxMinutesPerDay,
        @MappedCollection(idColumn = "cleaner_id") Set<CleanerRestriction> restrictions) {

    public Cleaner {
        // An immutable copy, so the record really is immutable.
        restrictions = Set.copyOf(restrictions);
    }

}
