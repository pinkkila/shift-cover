package com.pinkkila.backend.scheduling;

/**
 * Why a change isn't allowed. The ranker's blockers and the 422 {@code violations[]} use the same codes. The first
 * five are the hard rules in {@link ScheduleRules}, in the order it reports them. The rest are the action checks of
 * the visit and absence features, which decide whether a change may happen at all, also in this order.
 */
public enum ViolationCode {

    CLEANER_ABSENT("Poissa"),
    OVERLAP("Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)"),
    OUTSIDE_WORKING_HOURS("Työajan ulkopuolella"),
    MAX_MINUTES_EXCEEDED("Päivän enimmäistyöaika ylittyisi"),
    // The violation's message comes from the restriction instead: "Ei koirakohteita" or "Ei kissakohteita".
    PET_RESTRICTION("Lemmikkirajoitus"),
    DATE_IN_PAST("Mennyttä päivää ei voi muuttaa"),
    VISIT_CANCELLED("Peruttua käyntiä ei voi muuttaa"),
    // Only an open visit can be cancelled: the cancel message fits only a cancellation by the company.
    VISIT_NOT_OPEN("Vain avoimen käynnin voi perua"),
    NO_SUBSTITUTE_NEEDED("Käynnillä on vakiosiivooja, eikä tuuraajaa tarvita"),
    ALREADY_ASSIGNED("Siivooja hoitaa jo tämän käynnin"),
    // A move to the visit's own date and start time would change nothing.
    SAME_TIME("Käynti on jo tähän aikaan"),
    INVALID_ABSENCE_RANGE("Tarkista poissaolon päivät (enintään 14 päivää)");

    private final String message;

    ViolationCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

}
