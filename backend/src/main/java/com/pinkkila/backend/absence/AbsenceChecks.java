package com.pinkkila.backend.absence;

import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.scheduling.ViolationCode;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Whether an absence's dates can be reported. Pure: "today" is a parameter that the service takes from the
 * injected Clock, and only the date counts, so an absence can start today at any time of day.
 */
public final class AbsenceChecks {

    /**
     * At most two weeks, both dates included. A longer absence would change the contract's vakiosiivooja instead,
     * which is out of scope. The database's CHECK allows the same range.
     */
    private static final int MAX_DAYS = 14;

    private AbsenceChecks() {
    }

    /** @return the broken checks in the order of {@link ViolationCode}; empty means allowed */
    public static List<Violation> report(LocalDate startDate, LocalDate endDate, LocalDate today) {
        List<Violation> violations = new ArrayList<>();
        if (startDate.isBefore(today)) {
            violations.add(Violation.of(ViolationCode.DATE_IN_PAST));
        }
        if (endDate.isBefore(startDate) || ChronoUnit.DAYS.between(startDate, endDate) + 1 > MAX_DAYS) {
            violations.add(Violation.of(ViolationCode.INVALID_ABSENCE_RANGE));
        }
        return List.copyOf(violations);
    }

}
