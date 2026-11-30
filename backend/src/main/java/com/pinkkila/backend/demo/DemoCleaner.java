package com.pinkkila.backend.demo;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.scheduling.CleanerProfile;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * One of the seven fixed demo cleaners. The key links the cleaner to their contracts and visits in the generated
 * data until the database assigns IDs. Customers are placed in {@code customerAreas}, close to home.
 */
record DemoCleaner(
        int key,
        String firstName,
        String lastName,
        PostalArea homeArea,
        LocalTime workStart,
        LocalTime workEnd,
        int maxMinutesPerDay,
        Set<RestrictionType> restrictions,
        List<PostalArea> customerAreas) {

    boolean isFullTime() {
        return maxMinutesPerDay >= 450;
    }

    /** The cleaner as the scheduling rules see them, living at the centre of their home area. */
    CleanerProfile profile() {
        return new CleanerProfile(homeArea.centre(), workStart, workEnd, maxMinutesPerDay, restrictions);
    }

}
