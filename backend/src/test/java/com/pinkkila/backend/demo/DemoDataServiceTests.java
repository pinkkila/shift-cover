package com.pinkkila.backend.demo;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.cleaner.CleanerRestriction;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractFrequency;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerPet;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.scheduling.CleanerProfile;
import com.pinkkila.backend.scheduling.GeoPoint;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.TravelTime;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Resets against a real Postgres 18, with the clock on each day of a week, and checks what was written. */
@SpringBootTest
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
class DemoDataServiceTests {

    private static final ScheduleRules RULES = new ScheduleRules();

    @Autowired
    private DemoDataService demoDataService;
    @Autowired
    private MutableClock clock;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private VisitRepository visits;

    /** What the reset wrote, loaded back through the repositories. */
    private record Written(Map<Long, Cleaner> cleaners, Map<Long, Customer> customers, List<Contract> contracts,
                           List<Visit> visits) {
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-06"})
    void aResetOnAnyDayWritesValidDataNearThePlansTargets(LocalDate today) {
        clock.set(today.atTime(10, 0));

        // Any broken constraint would throw here and roll the whole reset back.
        demoDataService.reset("test");

        Written written = load();
        assertTheCountsAreInTheTargetRanges(written, today);
        assertEveryVisitPassesTheRulesOnItsCleanersDay(written);
        assertTheScenarioDayIsSetUp(written, DemoCalendar.scenarioDate(today));
    }

    @Test
    void aSecondResetGivesOnlyLargerIds() {
        demoDataService.reset("test");
        Written first = load();

        demoDataService.reset("test");
        Written second = load();

        assertThat(min(second.cleaners().keySet())).isGreaterThan(max(first.cleaners().keySet()));
        assertThat(min(second.customers().keySet())).isGreaterThan(max(first.customers().keySet()));
        assertThat(min(second.contracts().stream().map(Contract::id).toList()))
                .isGreaterThan(max(first.contracts().stream().map(Contract::id).toList()));
        assertThat(min(second.visits().stream().map(Visit::id).toList()))
                .isGreaterThan(max(first.visits().stream().map(Visit::id).toList()));
    }

    private void assertTheCountsAreInTheTargetRanges(Written written, LocalDate today) {
        long weekdays = DemoCalendar.windowStart(today).datesUntil(DemoCalendar.windowEnd(today).plusDays(1))
                .filter(date -> date.getDayOfWeek().getValue() <= DayOfWeek.FRIDAY.getValue()).count();
        double weeks = weekdays / 5.0;
        long biweekly = written.contracts().stream()
                .filter(contract -> contract.frequency() == ContractFrequency.BIWEEKLY).count();
        List<Visit> past = written.visits().stream().filter(visit -> visit.visitDate().isBefore(today)).toList();
        long bySubstitute = past.stream()
                .filter(visit -> !visit.assignedCleanerId().equals(visit.regularCleanerId())).count();
        int capacityPerWeek = 5 * written.cleaners().values().stream().mapToInt(Cleaner::maxMinutesPerDay).sum();

        assertThat(written.cleaners()).hasSize(7);
        // The main plan's targets since milestone 2b (measured: 84-92 customers, 51.5-54 visits a week, load 0.5).
        assertThat(written.customers()).as("customers").hasSizeBetween(75, 100);
        assertThat((double) biweekly / written.contracts().size()).as("BIWEEKLY share").isBetween(0.75, 0.85);
        assertThat(written.visits().size() / weeks).as("visits a week").isBetween(45.0, 60.0);
        assertThat((double) bySubstitute / past.size()).as("past visits by a substitute").isBetween(0.04, 0.07);
        assertThat(workingMinutes(written) / weeks / capacityPerWeek).as("load").isBetween(0.45, 0.60);
    }

    /** Visit minutes plus the travel between consecutive visits, summed over every cleaner's every day. */
    private static double workingMinutes(Written written) {
        return days(written).values().stream().mapToInt(day -> {
            int minutes = 0;
            for (int i = 0; i < day.size(); i++) {
                minutes += day.get(i).durationMinutes();
                if (i > 0) {
                    minutes += TravelTime.minutes(location(written, day.get(i - 1)), location(written, day.get(i)));
                }
            }
            return minutes;
        }).sum();
    }

    private static void assertEveryVisitPassesTheRulesOnItsCleanersDay(Written written) {
        days(written).values().forEach(day -> {
            Cleaner cleaner = written.cleaners().get(day.getFirst().assignedCleanerId().getId());
            for (Visit visit : day) {
                List<PlannedVisit> others = day.stream().filter(other -> other != visit)
                        .map(other -> planned(written, other)).toList();
                assertThat(RULES.check(profile(cleaner), planned(written, visit), others, List.of()))
                        .as("%s on %s, visit %d", cleaner.firstName(), visit.visitDate(), visit.id())
                        .isEmpty();
            }
        });
    }

    private static void assertTheScenarioDayIsSetUp(Written written, LocalDate scenarioDate) {
        Map<String, List<Visit>> byCleaner = written.visits().stream()
                .filter(visit -> visit.visitDate().equals(scenarioDate))
                .collect(Collectors.groupingBy(visit ->
                        written.cleaners().get(visit.assignedCleanerId().getId()).firstName()));

        assertThat(byCleaner.get("Aino")).hasSize(4);
        assertThat(byCleaner.get("Aino")).extracting(visit -> customer(written, visit).keyHandling())
                .contains(KeyHandling.AT_OFFICE);
        assertThat(byCleaner).hasSize(7);
        assertThat(byCleaner.values()).allSatisfy(day -> assertThat(day).hasSizeGreaterThanOrEqualTo(2));
    }

    private Written load() {
        return new Written(
                cleaners.findAll().stream().collect(Collectors.toMap(Cleaner::id, Function.identity())),
                customers.findAll().stream().collect(Collectors.toMap(Customer::id, Function.identity())),
                contracts.findAll(),
                visits.findAll());
    }

    /** Each cleaner's actual days, the visits in time order. */
    private static Map<List<Object>, List<Visit>> days(Written written) {
        return written.visits().stream()
                .sorted(Comparator.comparing(Visit::startTime))
                .collect(Collectors.groupingBy(visit -> List.of(visit.assignedCleanerId().getId(), visit.visitDate())));
    }

    private static CleanerProfile profile(Cleaner cleaner) {
        return new CleanerProfile(new GeoPoint(cleaner.homeLat(), cleaner.homeLon()), cleaner.workStart(),
                cleaner.workEnd(), cleaner.maxMinutesPerDay(),
                cleaner.restrictions().stream().map(CleanerRestriction::type).collect(Collectors.toSet()));
    }

    private static PlannedVisit planned(Written written, Visit visit) {
        return new PlannedVisit(visit.visitDate(), visit.startTime(), visit.durationMinutes(),
                location(written, visit),
                customer(written, visit).pets().stream().map(CustomerPet::type).collect(Collectors.toSet()));
    }

    private static GeoPoint location(Written written, Visit visit) {
        Customer customer = customer(written, visit);
        return new GeoPoint(customer.lat(), customer.lon());
    }

    private static Customer customer(Written written, Visit visit) {
        return written.customers().get(visit.customerId().getId());
    }

    private static long min(Collection<Long> ids) {
        return ids.stream().mapToLong(Long::longValue).min().orElseThrow();
    }

    private static long max(Collection<Long> ids) {
        return ids.stream().mapToLong(Long::longValue).max().orElseThrow();
    }

}
