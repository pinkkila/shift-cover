package com.pinkkila.backend.audit;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.LocalTime;

import static com.pinkkila.backend.shared.FinnishFormats.day;
import static com.pinkkila.backend.shared.FinnishFormats.time;
import static com.pinkkila.backend.shared.FinnishFormats.weekdayAndDay;

/**
 * The Finnish summaries in the change log (Muutosloki), built in one place. Names are never inflected, because the
 * genitive of an arbitrary name ("Ainon", "Ahmedin") can't be built reliably, and the absence type is never
 * mentioned.
 */
public final class ChangeSummaries {

    private ChangeSummaries() {
    }

    /** E.g. "Poissaolo: Aino 30.11.–1.12. Avoimiksi merkittiin 4 käyntiä." */
    public static String absenceReported(String cleanerFirstName, LocalDate startDate, LocalDate endDate,
                                         int flaggedVisits) {
        String dates = startDate.equals(endDate)
                ? day(startDate)
                : day(startDate) + "–" + day(endDate);
        return "Poissaolo: " + cleanerFirstName + " " + dates + " " + flagged(flaggedVisits);
    }

    /**
     * E.g. "Virtanen ma 30.11. klo 8.30: tuuraajaksi Bea.", and "… tuuraajaksi Dani (aiemmin Bea)." when a tuuraaja
     * is changed, so the change log shows who had the visit before.
     *
     * @param previousTuuraaja the visit's assigned cleaner before, if it wasn't the vakiosiivooja
     */
    public static String visitReassigned(String customerLastName, LocalDate date, LocalTime start,
                                         String tuuraaja, @Nullable String previousTuuraaja) {
        String summary = customerLastName + " " + weekdayAndDay(date) + " klo " + time(start)
                + ": tuuraajaksi " + tuuraaja;
        return previousTuuraaja == null ? summary + "." : summary + " (aiemmin " + previousTuuraaja + ").";
    }

    /** E.g. "Virtanen ma 30.11. klo 12.45: siirretty ti 1.12. klo 8.00." The board shows who has the visit now. */
    public static String visitRescheduled(String customerLastName, LocalDate fromDate, LocalTime fromStart,
                                          LocalDate toDate, LocalTime toStart) {
        return customerLastName + " " + weekdayAndDay(fromDate) + " klo " + time(fromStart) + ": siirretty "
                + weekdayAndDay(toDate) + " klo " + time(toStart) + ".";
    }

    /** E.g. "Virtanen ma 30.11. klo 12.45: peruttu." */
    public static String visitCancelled(String customerLastName, LocalDate date, LocalTime start) {
        return customerLastName + " " + weekdayAndDay(date) + " klo " + time(start) + ": peruttu.";
    }

    private static String flagged(int visits) {
        return switch (visits) {
            case 0 -> "Ei käyntejä poissaolon aikana.";
            case 1 -> "Avoimeksi merkittiin 1 käynti.";
            default -> "Avoimiksi merkittiin " + visits + " käyntiä.";
        };
    }

}
