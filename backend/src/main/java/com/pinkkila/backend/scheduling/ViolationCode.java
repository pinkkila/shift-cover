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
    NO_SUBSTITUTE_NEEDED("Käynnillä on vakiosiivooja, eikä tuuraajaa tarvita"),
    ALREADY_ASSIGNED("Siivooja hoitaa jo tämän käynnin"),
    INVALID_ABSENCE_RANGE("Tarkista poissaolon päivät (enintään 14 päivää)");

    private final String message;

    ViolationCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

}
