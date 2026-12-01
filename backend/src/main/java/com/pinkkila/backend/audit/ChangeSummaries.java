package com.pinkkila.backend.audit;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The Finnish summaries in the change log (Muutosloki), built in one place. Names are never inflected, because the
 * genitive of an arbitrary name ("Ainon", "Ahmedin") can't be built reliably, and the absence type is never
 * mentioned.
 */
public final class ChangeSummaries {

    private static final Locale FINNISH = Locale.forLanguageTag("fi-FI");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d.M.");
    private static final DateTimeFormatter WEEKDAY_AND_DAY = DateTimeFormatter.ofPattern("EEE d.M.", FINNISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H.mm", FINNISH);

    private ChangeSummaries() {
    }

    /** E.g. "Poissaolo: Aino 30.11.–1.12. Avoimiksi merkittiin 4 käyntiä." */
    public static String absenceReported(String cleanerFirstName, LocalDate startDate, LocalDate endDate,
                                         int flaggedVisits) {
        String dates = startDate.equals(endDate)
                ? DAY.format(startDate)
                : DAY.format(startDate) + "–" + DAY.format(endDate);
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
        String summary = customerLastName + " " + WEEKDAY_AND_DAY.format(date) + " klo " + TIME.format(start)
                + ": tuuraajaksi " + tuuraaja;
        return previousTuuraaja == null ? summary + "." : summary + " (aiemmin " + previousTuuraaja + ").";
    }

    private static String flagged(int visits) {
        return switch (visits) {
            case 0 -> "Ei käyntejä poissaolon aikana.";
            case 1 -> "Avoimeksi merkittiin 1 käynti.";
            default -> "Avoimiksi merkittiin " + visits + " käyntiä.";
        };
    }

}
