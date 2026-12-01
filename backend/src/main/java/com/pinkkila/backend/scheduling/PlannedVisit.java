package com.pinkkila.backend.scheduling;

import com.pinkkila.backend.customer.PetType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;

/** A visit as the rules see it: when, how long, where, and which pets live there. */
public record PlannedVisit(
        LocalDate date,
        LocalTime start,
        int durationMinutes,
        GeoPoint location,
        Set<PetType> pets) {

    public LocalDateTime startsAt() {
        return date.atTime(start);
    }

    /** A date-time, not a LocalTime, so a visit that would run past midnight can't wrap around to the morning. */
    public LocalDateTime endsAt() {
        return startsAt().plusMinutes(durationMinutes);
    }

    /** The same visit at another date and time: how long it takes, where it is and the pets stay the same. */
    public PlannedVisit movedTo(LocalDate newDate, LocalTime newStart) {
        return new PlannedVisit(newDate, newStart, durationMinutes, location, pets);
    }

}
