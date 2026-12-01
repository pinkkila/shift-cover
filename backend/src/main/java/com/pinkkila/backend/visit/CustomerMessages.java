package com.pinkkila.backend.visit;

import java.time.LocalDate;
import java.time.LocalTime;

import static com.pinkkila.backend.shared.FinnishFormats.time;
import static com.pinkkila.backend.shared.FinnishFormats.weekdayAndDay;

/**
 * The message drafted for the customer after a change, in the four variants of the main plan. The supervisor copies
 * it and sends it with whatever they use: nothing here is stored or sent.
 *
 * <p>First names only, and never the reason for an absence: the vakiosiivooja "on estynyt", whatever the absence
 * type. Pure, so every variant is tested word for word.
 */
public final class CustomerMessages {

    private CustomerMessages() {
    }

    /** E.g. "Hei Liisa! Vakiosiivoojasi on estynyt ma 30.11. Käyntisi klo 8.30 hoitaa tuuraajana Bea." */
    public static String reassigned(String customerFirstName, Visit visit, String tuuraajaFirstName) {
        // No period after the date: its own period ("30.11.") ends the sentence.
        return "Hei %s! Vakiosiivoojasi on estynyt %s Käyntisi klo %s hoitaa tuuraajana %s.".formatted(
                customerFirstName, weekdayAndDay(visit.visitDate()), time(visit.startTime()), tuuraajaFirstName);
    }

    /**
     * The visit moved to {@code newDate} at {@code newStart}. An open visit was moved because its vakiosiivooja is
     * away; a scheduled one, also one with a tuuraaja, because the customer asked.
     *
     * @param before the visit as it was before the move, which decides the variant
     */
    public static String moved(String customerFirstName, Visit before, LocalDate newDate, LocalTime newStart) {
        String newTime = weekdayAndDay(newDate) + " klo " + time(newStart);
        return switch (before.status()) {
            case SCHEDULED -> "Hei %s! Käyntisi on siirretty: %s.".formatted(customerFirstName, newTime);
            case NEEDS_REASSIGNMENT -> ("Hei %s! Vakiosiivoojasi on estynyt %s, joten siirsimme käyntisi: %s. "
                    + "Pahoittelemme muutosta. Jos aika ei sovi, vastaa tähän viestiin.")
                    .formatted(customerFirstName, weekdayAndDay(before.visitDate()), newTime);
            // The checks refuse to move a cancelled visit before any message is drafted.
            case CANCELLED -> throw new IllegalArgumentException("A cancelled visit is never moved");
        };
    }

    /** E.g. "Hei Liisa! Käyntisi ma 30.11. klo 8.30 on valitettavasti peruttu. Pahoittelemme. …" */
    public static String cancelled(String customerFirstName, Visit visit) {
        return ("Hei %s! Käyntisi %s klo %s on valitettavasti peruttu. Pahoittelemme. "
                + "Jos haluat sopia uuden ajan, vastaa tähän viestiin.")
                .formatted(customerFirstName, weekdayAndDay(visit.visitDate()), time(visit.startTime()));
    }

}
