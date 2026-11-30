package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.cleaner.RestrictionType;

import java.time.LocalTime;
import java.util.Set;

/**
 * What the rules need to know about a cleaner. The working hours apply Monday to Friday. The trip from home isn't
 * working time, but the home location is here because the ranker measures travel from it.
 */
public record CleanerProfile(
        GeoPoint home,
        LocalTime workStart,
        LocalTime workEnd,
        int maxMinutesPerDay,
        Set<RestrictionType> restrictions) {
}
