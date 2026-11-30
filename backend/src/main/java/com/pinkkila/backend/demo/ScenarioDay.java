package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;

import java.util.List;
import java.util.Set;

/**
 * The hand-written scenario day: the scenario weekday in parity 0, for all seven cleaners, all {@code BIWEEKLY}.
 * Reporting Aino's absence on it shows every branch of the substitute search, using the scheduling rules alone:
 *
 * <ol>
 *   <li>Liisa Virtanen: only Bea is free, she is close, and she has done Liisa's visit twice before.</li>
 *   <li>A dog home next to Eero's previous visit: Eero is the closest but has "Ei koirakohteita"; Dani is free
 *       but farther away.</li>
 *   <li>Carita is free but would go over her maximum minutes; Dani again is farther away.</li>
 *   <li>Nobody can take it: everyone else is busy or outside their working hours, so it has to be moved.</li>
 * </ol>
 *
 * <p>Aino's own day passes her rules: 120 + 90 + 90 + 90 = 390 visit minutes and 13 + 14 + 14 = 41 minutes of
 * travel, 431 of her 450. The times are tight on purpose, so change them only with {@code ScenarioDayTests}.
 */
final class ScenarioDay {

    static final int AINO = 0;
    static final int BEA = 1;
    static final int CARITA = 2;
    static final int DANI = 3;
    static final int EERO = 4;
    static final int FANNI = 5;
    static final int GRETA = 6;

    record ScenarioCustomer(String firstName, String lastName, String streetAddress, String postalCode, double lat,
                            double lon, KeyHandling keyHandling, Set<PetType> pets, String notes) {
    }

    record ScenarioVisit(int cleanerKey, String start, int durationMinutes, ScenarioCustomer customer) {
    }

    /**
     * The fixed history behind visit 1: Bea did Liisa's visits four and six weeks before the scenario date, while
     * Aino was away, and Aino did the one two weeks before. Liisa's visit is every other week, so the six-week
     * window holds exactly these three past visits.
     */
    static final int HISTORY_VISIT = 0;
    static final int HISTORY_CLEANER = BEA;
    static final List<Integer> HISTORY_WEEKS_BACK = List.of(4, 6);

    static final List<ScenarioVisit> VISITS = List.of(
            // Aino, visits 1-4 in this order.
            new ScenarioVisit(AINO, "08:30", 120, new ScenarioCustomer("Liisa", "Virtanen", "Esimerkkikuja 4",
                    "00560", 60.2060, 24.9750, KeyHandling.AT_OFFICE, Set.of(PetType.DOG),
                    "Imuri eteisen kaapissa.")),
            new ScenarioVisit(AINO, "10:45", 90, new ScenarioCustomer("Kaarina", "Laine", "Demorinne 7",
                    "00560", 60.2000, 24.9780, KeyHandling.KEY_BOX, Set.of(PetType.DOG), "")),
            new ScenarioVisit(AINO, "12:30", 90, new ScenarioCustomer("Matti", "Heikkinen", "Kuvitelmakatu 12",
                    "00550", 60.1980, 24.9600, KeyHandling.CUSTOMER_HOME, Set.of(), "")),
            new ScenarioVisit(AINO, "14:15", 90, new ScenarioCustomer("Sari", "Nieminen", "Esimerkkitie 9",
                    "00610", 60.2080, 24.9540, KeyHandling.AT_OFFICE, Set.of(), "Kengät pois eteisessä.")),

            // Bea is free until her 10.45 visit, 13 minutes from Liisa's.
            new ScenarioVisit(BEA, "10:45", 135, new ScenarioCustomer("Anna", "Mäki", "Demokatu 3",
                    "00550", 60.1990, 24.9660, KeyHandling.KEY_BOX, Set.of(), "")),
            new ScenarioVisit(BEA, "13:30", 135, new ScenarioCustomer("Juha", "Salo", "Kuvitelmakuja 18",
                    "00530", 60.1850, 24.9530, KeyHandling.CUSTOMER_HOME, Set.of(PetType.CAT), "")),

            // Carita's day is full enough that visit 3 would take her over 450 minutes.
            new ScenarioVisit(CARITA, "07:30", 135, new ScenarioCustomer("Helena", "Koski", "Esimerkkipolku 2",
                    "00250", 60.1860, 24.9190, KeyHandling.KEY_BOX, Set.of(), "")),
            new ScenarioVisit(CARITA, "10:00", 120, new ScenarioCustomer("Timo", "Lehto", "Demokaari 15",
                    "00250", 60.1880, 24.9220, KeyHandling.AT_OFFICE, Set.of(PetType.DOG), "")),
            new ScenarioVisit(CARITA, "14:30", 90, new ScenarioCustomer("Marja", "Korhonen", "Kuvitelmarinne 6",
                    "00260", 60.1790, 24.9240, KeyHandling.CUSTOMER_HOME, Set.of(), "Huonekasvit kastellaan.")),

            // Dani has a long gap in the middle of the day, far from Aino's customers.
            new ScenarioVisit(DANI, "08:00", 105, new ScenarioCustomer("Antti", "Mäkinen", "Demotie 21",
                    "00200", 60.1580, 24.8780, KeyHandling.KEY_BOX, Set.of(PetType.DOG), "")),
            new ScenarioVisit(DANI, "14:45", 105, new ScenarioCustomer("Päivi", "Saarinen", "Esimerkkikatu 8",
                    "00180", 60.1650, 24.9220, KeyHandling.AT_OFFICE, Set.of(), "")),

            // Eero lives and works next to visit 2, and is free at its time.
            new ScenarioVisit(EERO, "07:30", 150, new ScenarioCustomer("Pekka", "Lehtinen", "Kuvitelmatie 5",
                    "00580", 60.1890, 24.9790, KeyHandling.CUSTOMER_HOME, Set.of(), "")),
            new ScenarioVisit(EERO, "12:45", 135, new ScenarioCustomer("Tuula", "Salminen", "Demopolku 11",
                    "00570", 60.1870, 25.0080, KeyHandling.KEY_BOX, Set.of(PetType.CAT), "")),

            // The part-timers work in Espoo and Vantaa and finish before visit 4 ends.
            new ScenarioVisit(FANNI, "08:00", 120, new ScenarioCustomer("Elina", "Järvinen", "Esimerkkirinne 3",
                    "02100", 60.1760, 24.8060, KeyHandling.KEY_BOX, Set.of(), "")),
            new ScenarioVisit(FANNI, "10:30", 90, new ScenarioCustomer("Ville", "Heinonen", "Kuvitelmakaari 14",
                    "02150", 60.1860, 24.8290, KeyHandling.AT_OFFICE, Set.of(PetType.DOG), "")),
            new ScenarioVisit(GRETA, "09:00", 120, new ScenarioCustomer("Sanna", "Turunen", "Demokuja 9",
                    "01300", 60.2920, 25.0440, KeyHandling.CUSTOMER_HOME, Set.of(), "")),
            new ScenarioVisit(GRETA, "11:15", 90, new ScenarioCustomer("Jari", "Rantanen", "Esimerkkikaari 1",
                    "01300", 60.2950, 25.0400, KeyHandling.KEY_BOX, Set.of(PetType.CAT), "")));

    private ScenarioDay() {
    }

}
