package com.pinkkila.backend.demo;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.scheduling.GeoPoint;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;


import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
/** The fixed tables the demo data is generated from. Everything here is fictional except the postal areas. */
final class DemoTables {

    /**
     * Real postal areas in Helsinki, Espoo and Vantaa, with approximate centres. Only the distances between them
     * matter (travel times), so a few hundred metres off is fine.
     */
    static final List<PostalArea> POSTAL_AREAS = List.of(
            area("00100", "Helsinki", "Keskusta", 60.1710, 24.9410),
            area("00180", "Helsinki", "Kamppi", 60.1650, 24.9220),
            area("00200", "Helsinki", "Lauttasaari", 60.1580, 24.8780),
            area("00250", "Helsinki", "Taka-Töölö", 60.1860, 24.9190),
            area("00260", "Helsinki", "Keski-Töölö", 60.1780, 24.9230),
            area("00270", "Helsinki", "Meilahti", 60.1920, 24.9050),
            area("00330", "Helsinki", "Munkkiniemi", 60.1980, 24.8780),
            area("00500", "Helsinki", "Sörnäinen", 60.1860, 24.9640),
            area("00510", "Helsinki", "Alppila", 60.1920, 24.9480),
            area("00530", "Helsinki", "Kallio", 60.1840, 24.9510),
            area("00550", "Helsinki", "Vallila", 60.1950, 24.9580),
            area("00560", "Helsinki", "Toukola", 60.2060, 24.9750),
            area("00570", "Helsinki", "Kulosaari", 60.1870, 25.0080),
            area("00580", "Helsinki", "Hermanni", 60.1900, 24.9760),
            area("00600", "Helsinki", "Koskela", 60.2170, 24.9640),
            area("00610", "Helsinki", "Käpylä", 60.2130, 24.9480),
            area("00700", "Helsinki", "Malmi", 60.2510, 25.0100),
            area("00810", "Helsinki", "Herttoniemi", 60.1950, 25.0310),
            area("02100", "Espoo", "Tapiola", 60.1760, 24.8060),
            area("02150", "Espoo", "Otaniemi", 60.1860, 24.8290),
            area("02200", "Espoo", "Niittykumpu", 60.1720, 24.7700),
            area("02600", "Espoo", "Leppävaara", 60.2190, 24.8130),
            area("01300", "Vantaa", "Tikkurila", 60.2920, 25.0440),
            area("01350", "Vantaa", "Hiekkaharju", 60.3020, 25.0490));

    /**
     * Five full-time cleaners (450 min a day, 8-17) and two part-time ones (300). Hours are agreed per person inside
     * 8-17: Fanni works the mornings and Greta the afternoons, so one of them is often free when a visit opens.
     * Each serves the postal areas around their home, so travel stays short.
     *
     * <p>A calendar is regular customers, filled with one-off cleanings as needed. A full-timer has one weekday
     * without regular customers and a part-timer two (regular customers on three days), on a rota that gives every
     * weekday at least one: that free calendar time is where tuuraus fits.
     */
    static final List<DemoCleaner> CLEANERS = List.of(
            // The scenario cleaner: reporting her absence is the demo script.
            cleaner(0, "Aino", "Laaksonen", "00610", "08:00", "17:00", 450, Set.of(), Set.of(MONDAY),
                    "00610", "00560", "00550", "00600"),
            cleaner(1, "Bea", "Lindholm", "00530", "08:00", "17:00", 450, Set.of(), Set.of(TUESDAY),
                    "00530", "00510", "00500", "00550"),
            cleaner(2, "Carita", "Nyman", "00250", "08:00", "17:00", 450, Set.of(), Set.of(WEDNESDAY),
                    "00250", "00260", "00270", "00100"),
            cleaner(3, "Dani", "Korpela", "00200", "08:00", "17:00", 450, Set.of(RestrictionType.NO_CATS),
                    Set.of(THURSDAY), "00200", "00180", "00330"),
            cleaner(4, "Eero", "Hakala", "00580", "08:00", "17:00", 450, Set.of(RestrictionType.NO_DOGS),
                    Set.of(FRIDAY), "00580", "00560", "00570", "00810"),
            cleaner(5, "Fanni", "Rautio", "02100", "08:00", "14:00", 300, Set.of(), Set.of(MONDAY, WEDNESDAY),
                    "02100", "02150", "02200", "02600"),
            cleaner(6, "Greta", "Sjöberg", "01300", "11:00", "17:00", 300, Set.of(), Set.of(TUESDAY, THURSDAY),
                    "01300", "01350", "00700"));

    /** Common Finnish first names for customers. None of them is a cleaner's name, so the board never mixes them. */
    static final List<String> FIRST_NAMES = List.of(
            "Liisa", "Anna", "Maria", "Helena", "Johanna", "Kaarina", "Marja", "Tuula", "Päivi", "Sari",
            "Elina", "Sanna", "Laura", "Emilia", "Veera", "Oona", "Hanna", "Kirsi", "Minna", "Riikka",
            "Mikko", "Juha", "Timo", "Matti", "Jari", "Antti", "Pekka", "Ville", "Heikki", "Kari",
            "Petri", "Aleksi", "Eetu", "Niko", "Jussi", "Markku", "Tapio", "Lauri", "Ilkka", "Olli");

    /** Common Finnish last names for customers, without the cleaners' last names. */
    static final List<String> LAST_NAMES = List.of(
            "Virtanen", "Korhonen", "Mäkinen", "Nieminen", "Mäkelä", "Hämäläinen", "Laine", "Heikkinen", "Koskinen",
            "Järvinen", "Lehtonen", "Lehtinen", "Saarinen", "Salminen", "Heinonen", "Niemi", "Heikkilä", "Kinnunen",
            "Salonen", "Turunen", "Salo", "Laitinen", "Tuominen", "Rantanen", "Karjalainen", "Jokinen", "Mattila",
            "Savolainen", "Lahtinen", "Ahonen", "Mäki", "Koski", "Lehto", "Hiltunen", "Miettinen", "Pitkänen",
            "Väisänen", "Leinonen", "Kettunen", "Seppälä");

    /** Obviously fictional street names, so a street and a real postal code never form a real address. */
    static final List<String> STREET_PREFIXES = List.of("Esimerkki", "Demo", "Kuvitelma");
    static final List<String> STREET_SUFFIXES = List.of("tie", "katu", "kuja", "polku", "rinne", "kaari");

    /** Short, generic notes. Never a key or door code. Most customers have none. */
    static final List<String> NOTES = List.of(
            "Imuri eteisen kaapissa.",
            "Kengät pois eteisessä.",
            "Siivousvälineet kylpyhuoneen kaapissa.",
            "Parketti: ei märkäpyyhintää.",
            "Huonekasvit kastellaan.",
            "Ikkunat vain erikseen pyydettäessä.",
            "Pyykit saa jättää kuivumaan.",
            "Pysäköinti pihalla vieraspaikalle.");

    private DemoTables() {
    }

    static PostalArea postalArea(String code) {
        return POSTAL_AREAS.stream()
                .filter(area -> area.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No postal area " + code));
    }

    private static PostalArea area(String code, String city, String district, double lat, double lon) {
        return new PostalArea(code, city, district, new GeoPoint(lat, lon));
    }

    private static DemoCleaner cleaner(int key, String firstName, String lastName, String homeArea, String workStart,
                                       String workEnd, int maxMinutesPerDay, Set<RestrictionType> restrictions,
                                       Set<DayOfWeek> daysWithoutRegularCustomers, String... customerAreas) {
        return new DemoCleaner(key, firstName, lastName, postalArea(homeArea), LocalTime.parse(workStart),
                LocalTime.parse(workEnd), maxMinutesPerDay, restrictions, daysWithoutRegularCustomers,
                Arrays.stream(customerAreas).map(DemoTables::postalArea).toList());
    }

}
