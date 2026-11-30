package com.pinkkila.backend.scheduling;

import java.time.LocalDate;

/** An absence as the rules see it: both dates inclusive. */
public record AbsencePeriod(LocalDate startDate, LocalDate endDate) {

    public boolean covers(LocalDate date) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

}
