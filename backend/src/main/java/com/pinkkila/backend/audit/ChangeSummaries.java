package com.pinkkila.backend.audit;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * The Finnish summaries in the change log (Muutosloki), built in one place. Names are never inflected, because the
 * genitive of an arbitrary name ("Ainon", "Ahmedin") can't be built reliably, and the absence type is never
 * mentioned.
 */
public final class ChangeSummaries {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d.M.");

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

    private static String flagged(int visits) {
        return switch (visits) {
            case 0 -> "Ei käyntejä poissaolon aikana.";
            case 1 -> "Avoimeksi merkittiin 1 käynti.";
            default -> "Avoimiksi merkittiin " + visits + " käyntiä.";
        };
    }

}
