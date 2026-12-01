package com.pinkkila.backend.demo;

/**
 * How far the example has got, for the "Kokeile näin" hint. It goes by Aino as the vakiosiivooja: if a tuuraaja who
 * took one of her visits falls ill too, the reopened visit keeps the example in progress.
 */
public enum ScenarioState {

    /** No absence of Aino's covers the scenario date. */
    NOT_STARTED,

    /** One does, and a visit with Aino as its vakiosiivooja is still open on the scenario date or later. */
    IN_PROGRESS,

    /**
     * One does, and none of those visits is open any more. "Or later" keeps this true when the absence lasts more
     * than one day: the hint then says "Kaikki Ainon käynnit on hoidettu" only when they all are.
     */
    COMPLETED;

    static ScenarioState of(boolean absentOnScenarioDate, boolean openVisitsLeft) {
        if (!absentOnScenarioDate) {
            return NOT_STARTED;
        }
        return openVisitsLeft ? IN_PROGRESS : COMPLETED;
    }

}
