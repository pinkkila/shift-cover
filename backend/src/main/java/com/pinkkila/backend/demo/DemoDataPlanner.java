package com.pinkkila.backend.demo;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.scheduling.GeoPoint;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.TravelTime;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Plans the demo data in memory: pure, with no Spring and no database. A fixed seed makes it deterministic, so
 * the same date always gives exactly the same data.
 *
 * <p>The schedule is a two-week template of ten template days (weekday × week parity). The scenario day is
 * hand-written ({@link ScenarioDay}). On the other nine, each cleaner gets customers in their own postal areas,
 * one after another, and every placement must pass {@link ScheduleRules} against the day built so far, except on
 * the cleaner's days without regular customers. The contracts are then turned into visits by
 * {@link DemoVisitPlanner}.
 */
final class DemoDataPlanner {

    private static final long SEED = 20261130L;
    /**
     * Its own instance, never the bean: a test that stubs the bean's rules would otherwise also generate its demo
     * data without them.
     */
    private static final ScheduleRules RULES = new ScheduleRules();
    private static final List<DayOfWeek> WEEKDAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
    private static final List<Integer> BOTH_PARITIES = List.of(0, 1);
    /** How often a day's first slot holds a WEEKLY contract (never on the scenario weekday). */
    private static final double WEEKLY_SHARE = 0.8;
    /** How often a full-timer's day gets a third visit, so the daily maximum still blocks someone on its own. */
    private static final double THIRD_VISIT_SHARE = 0.15;
    /** How often a part-timer's day gets a second visit. */
    private static final double PART_TIME_SECOND_VISIT_SHARE = 0.3;
    private static final int MIN_DURATION = 90;
    private static final double DOG_SHARE = 0.2;
    private static final double CAT_SHARE = 0.15;
    private static final double NOTES_SHARE = 0.3;

    private record Name(String first, String last) {
    }

    /** One cleaner's day in the two-week template. */
    private record TemplateDay(int cleanerKey, DayOfWeek weekday, int parity) {
    }

    private final LocalDate today;
    private final LocalDate scenarioDate;
    private final LocalDate windowStart;
    private final Random random = new Random(SEED);
    private final Deque<Name> unusedNames;
    private final List<DemoCustomer> customers = new ArrayList<>();
    private final List<DemoContract> contracts = new ArrayList<>();
    private final Map<TemplateDay, List<PlannedVisit>> templateDays = new HashMap<>();
    /** The contract keys of {@link ScenarioDay#VISITS}, in the same order. */
    private final List<Integer> scenarioContractKeys = new ArrayList<>();

    private DemoDataPlanner(LocalDate today) {
        this.today = today;
        this.scenarioDate = DemoCalendar.scenarioDate(today);
        this.windowStart = DemoCalendar.windowStart(today);
        this.unusedNames = shuffledNames();
    }

    static DemoData plan(LocalDate today) {
        return new DemoDataPlanner(today).build();
    }

    private DemoData build() {
        ScenarioDay.VISITS.forEach(this::addScenarioVisit);
        for (DayOfWeek weekday : WEEKDAYS) {
            for (DemoCleaner cleaner : DemoTables.CLEANERS) {
                planWeekday(cleaner, weekday);
            }
        }
        List<DemoVisit> visits = DemoVisitPlanner.plan(customers, contracts, today, random,
                scenarioContractKeys.get(ScenarioDay.HISTORY_VISIT));
        return new DemoData(DemoTables.CLEANERS, List.copyOf(customers), List.copyOf(contracts), visits);
    }

    private void addScenarioVisit(ScenarioDay.ScenarioVisit visit) {
        ScenarioDay.ScenarioCustomer c = visit.customer();
        DemoCustomer customer = new DemoCustomer(customers.size(), c.firstName(), c.lastName(), c.streetAddress(),
                DemoTables.postalArea(c.postalCode()), phone(customers.size()), new GeoPoint(c.lat(), c.lon()),
                c.keyHandling(), c.notes(), c.pets());
        customers.add(customer);
        scenarioContractKeys.add(contracts.size());
        addContract(customer, visit.cleanerKey(), scenarioDate.getDayOfWeek(), List.of(0),
                ContractFrequency.BIWEEKLY, LocalTime.parse(visit.start()), visit.durationMinutes());
    }

    /**
     * Both template days of one weekday for one cleaner: an optional WEEKLY first slot, then BIWEEKLY visits. None on
     * the cleaner's day without regular customers.
     */
    private void planWeekday(DemoCleaner cleaner, DayOfWeek weekday) {
        if (cleaner.daysWithoutRegularCustomers().contains(weekday)) {
            return;
        }
        boolean scenarioWeekday = weekday == scenarioDate.getDayOfWeek();
        if (!scenarioWeekday && random.nextDouble() < WEEKLY_SHARE) {
            tryPlace(cleaner, weekday, BOTH_PARITIES, ContractFrequency.WEEKLY);
        }
        for (int parity : BOTH_PARITIES) {
            if (scenarioWeekday && parity == 0) {
                continue; // The hand-written scenario day.
            }
            // On a day with regular customers: full-time two (sometimes three), part-time one (sometimes two). The
            // rest of the calendar is room for one-off cleanings and tuuraus, which SubstituteAvailabilityTests
            // checks.
            int target = cleaner.isFullTime()
                    ? 2 + (random.nextDouble() < THIRD_VISIT_SHARE ? 1 : 0)
                    : 1 + (random.nextDouble() < PART_TIME_SECOND_VISIT_SHARE ? 1 : 0);
            while (visits(cleaner.key(), weekday, parity).size() < target
                    && tryPlace(cleaner, weekday, List.of(parity), ContractFrequency.BIWEEKLY)) {
                // Placed one more.
            }
        }
    }

    /**
     * Places a new customer's contract after the cleaner's last visit on the given template days: the previous end
     * plus the travel time and the break, rounded up to 15 minutes. Tries a random duration first and then the
     * shortest.
     *
     * @return false when nothing fits, which ends the cleaner's day
     */
    private boolean tryPlace(DemoCleaner cleaner, DayOfWeek weekday, List<Integer> parities,
                             ContractFrequency frequency) {
        PostalArea area = cleaner.customerAreas().get(random.nextInt(cleaner.customerAreas().size()));
        GeoPoint location = jitter(area.centre());
        Set<PetType> pets = pets(cleaner.restrictions());
        int randomDuration = MIN_DURATION + 15 * random.nextInt(7);
        int startMinute = nextStartMinute(cleaner, weekday, parities, location);
        if (startMinute + MIN_DURATION > cleaner.workEnd().toSecondOfDay() / 60) {
            return false;
        }
        LocalTime start = LocalTime.ofSecondOfDay(startMinute * 60L);
        for (int duration : List.of(randomDuration, MIN_DURATION)) {
            if (fits(cleaner, weekday, parities, start, duration, location, pets)) {
                DemoCustomer customer = newCustomer(area, location, pets);
                addContract(customer, cleaner.key(), weekday, parities, frequency, start, duration);
                return true;
            }
        }
        return false;
    }

    /**
     * On an empty day, the first visit starts somewhere in the first third of the working day (8.00-11.00 for a
     * full-timer), so not every morning is booked. After that, each visit starts right after the travel and the
     * break.
     */
    private int nextStartMinute(DemoCleaner cleaner, DayOfWeek weekday, List<Integer> parities, GeoPoint location) {
        int start = -1; // No visit yet on these days.
        for (int parity : parities) {
            List<PlannedVisit> day = visits(cleaner.key(), weekday, parity);
            if (!day.isEmpty()) {
                PlannedVisit last = day.getLast();
                int arrival = last.endsAt().toLocalTime().toSecondOfDay() / 60
                        + TravelTime.minutes(last.location(), location) + ScheduleRules.BREAK_BETWEEN_VISITS_MINUTES;
                start = Math.max(start, roundUpToQuarter(arrival));
            }
        }
        return start >= 0 ? start : firstStartMinute(cleaner);
    }

    private int firstStartMinute(DemoCleaner cleaner) {
        int workStart = cleaner.workStart().toSecondOfDay() / 60;
        int firstThird = (cleaner.workEnd().toSecondOfDay() / 60 - workStart) / 3;
        return workStart + 15 * random.nextInt(firstThird / 15 + 1);
    }

    private boolean fits(DemoCleaner cleaner, DayOfWeek weekday, List<Integer> parities, LocalTime start,
                         int duration, GeoPoint location, Set<PetType> pets) {
        return parities.stream().allMatch(parity -> RULES.check(cleaner.profile(),
                new PlannedVisit(DemoCalendar.templateDate(scenarioDate, weekday, parity), start, duration, location,
                        pets),
                visits(cleaner.key(), weekday, parity), List.of()).isEmpty());
    }

    private void addContract(DemoCustomer customer, int cleanerKey, DayOfWeek weekday, List<Integer> parities,
                             ContractFrequency frequency, LocalTime start, int duration) {
        // A WEEKLY contract repeats every week from its parity-0 date, a BIWEEKLY one every other week.
        int stepDays = frequency == ContractFrequency.WEEKLY ? 7 : 14;
        LocalDate templateDate = DemoCalendar.templateDate(scenarioDate, weekday, parities.getFirst());
        contracts.add(new DemoContract(contracts.size(), customer.key(), cleanerKey, frequency,
                DemoCalendar.firstOccurrence(templateDate, stepDays, windowStart), start, duration));
        for (int parity : parities) {
            visits(cleanerKey, weekday, parity).add(new PlannedVisit(
                    DemoCalendar.templateDate(scenarioDate, weekday, parity), start, duration, customer.location(),
                    customer.pets()));
        }
    }

    private List<PlannedVisit> visits(int cleanerKey, DayOfWeek weekday, int parity) {
        return templateDays.computeIfAbsent(new TemplateDay(cleanerKey, weekday, parity), key -> new ArrayList<>());
    }

    private DemoCustomer newCustomer(PostalArea area, GeoPoint location, Set<PetType> pets) {
        Name name = unusedNames.pop();
        String street = DemoTables.STREET_PREFIXES.get(random.nextInt(DemoTables.STREET_PREFIXES.size()))
                + DemoTables.STREET_SUFFIXES.get(random.nextInt(DemoTables.STREET_SUFFIXES.size()))
                + " " + (1 + random.nextInt(40));
        String notes = random.nextDouble() < NOTES_SHARE
                ? DemoTables.NOTES.get(random.nextInt(DemoTables.NOTES.size()))
                : "";
        DemoCustomer customer = new DemoCustomer(customers.size(), name.first(), name.last(), street, area,
                phone(customers.size()), location, keyHandling(), notes, pets);
        customers.add(customer);
        return customer;
    }

    /** Up to about 450 m from the area's centre in each direction. */
    private GeoPoint jitter(GeoPoint centre) {
        double lat = centre.lat() + (random.nextDouble() - 0.5) * 0.008;
        double lon = centre.lon() + (random.nextDouble() - 0.5) * 0.016;
        return new GeoPoint(Math.round(lat * 1e5) / 1e5, Math.round(lon * 1e5) / 1e5);
    }

    /** Never a pet the cleaner's restrictions forbid, so a cleaner is never the regular cleaner of such a home. */
    private Set<PetType> pets(Set<RestrictionType> restrictions) {
        boolean dog = random.nextDouble() < DOG_SHARE;
        boolean cat = random.nextDouble() < CAT_SHARE;
        Set<PetType> pets = EnumSet.noneOf(PetType.class);
        if (dog && !restrictions.contains(RestrictionType.NO_DOGS)) {
            pets.add(PetType.DOG);
        }
        if (cat && !restrictions.contains(RestrictionType.NO_CATS)) {
            pets.add(PetType.CAT);
        }
        return Set.copyOf(pets);
    }

    private KeyHandling keyHandling() {
        double draw = random.nextDouble();
        if (draw < 0.4) {
            return KeyHandling.KEY_BOX;
        }
        return draw < 0.75 ? KeyHandling.AT_OFFICE : KeyHandling.CUSTOMER_HOME;
    }

    /** Every name combination once, in a seeded order, without the scenario customers' names. */
    private Deque<Name> shuffledNames() {
        Set<Name> scenarioNames = new HashSet<>();
        ScenarioDay.VISITS.forEach(v -> scenarioNames.add(new Name(v.customer().firstName(), v.customer().lastName())));
        List<Name> names = new ArrayList<>();
        for (String first : DemoTables.FIRST_NAMES) {
            for (String last : DemoTables.LAST_NAMES) {
                Name name = new Name(first, last);
                if (!scenarioNames.contains(name)) {
                    names.add(name);
                }
            }
        }
        Collections.shuffle(names, random);
        return new ArrayDeque<>(names);
    }

    /** Obviously fake: 040 000 0001, 040 000 0002, ... */
    private static String phone(int customerKey) {
        return "040 000 %04d".formatted(customerKey + 1);
    }

    private static int roundUpToQuarter(int minuteOfDay) {
        return (minuteOfDay + 14) / 15 * 15;
    }

}
