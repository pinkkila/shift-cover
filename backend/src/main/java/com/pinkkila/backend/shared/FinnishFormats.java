package com.pinkkila.backend.shared;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Dates and times as the supervisor and the customers read them: "ma 30.11.", "30.11." and "8.30". The change log
 * and the customer messages both use these, so the two never format a date differently.
 */
public final class FinnishFormats {

    private static final Locale FINNISH = Locale.forLanguageTag("fi-FI");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d.M.");
    private static final DateTimeFormatter WEEKDAY_AND_DAY = DateTimeFormatter.ofPattern("EEE d.M.", FINNISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H.mm", FINNISH);

    private FinnishFormats() {
    }

    /** E.g. "30.11." */
    public static String day(LocalDate date) {
        return DAY.format(date);
    }

    /** E.g. "ma 30.11." */
    public static String weekdayAndDay(LocalDate date) {
        return WEEKDAY_AND_DAY.format(date);
    }

    /** E.g. "8.30" or "14.05". */
    public static String time(LocalTime time) {
        return TIME.format(time);
    }

}
