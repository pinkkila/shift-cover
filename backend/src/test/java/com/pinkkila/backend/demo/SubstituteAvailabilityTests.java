package com.pinkkila.backend.demo;

import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.scheduling.ViolationCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.pinkkila.backend.scheduling.ViolationCode.MAX_MINUTES_EXCEEDED;
import static com.pinkkila.backend.scheduling.ViolationCode.OUTSIDE_WORKING_HOURS;
import static com.pinkkila.backend.scheduling.ViolationCode.OVERLAP;
import static com.pinkkila.backend.scheduling.ViolationCode.PET_RESTRICTION;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Whether the demo data leaves room for tuuraus, as a real calendar does (milestone 2b): with every cleaner absent
 * in turn on every weekday of the next four weeks, each of their visits is checked against the other cleaners'
 * days with the same {@link ScheduleRules} the substitute search uses. Most visits must have a tuuraaja and many more
 * than one, so the ranking shows; "nobody" must stay a real case, and every rule must still block someone on its
 * own.
 */
class SubstituteAvailabilityTests {

    private static final ScheduleRules RULES = new ScheduleRules();

    private record CleanerDay(int cleanerKey, LocalDate date) {
    }

    /** One "today" for each day of a week, so every scenario weekday and both weekend cases are covered. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-06"})
    void mostVisitsOfAnAbsentCleanerHaveATuuraajaAndManyHaveMoreThanOne(LocalDate today) {
        DemoData data = DemoDataPlanner.plan(today);
        Map<CleanerDay, List<PlannedVisit>> days = nextFourWeeks(data, today);

        int visits = 0;
        int withATuuraaja = 0;
        int withTwoOrMore = 0;
        Set<ViolationCode> blockers = EnumSet.noneOf(ViolationCode.class);
        for (Map.Entry<CleanerDay, List<PlannedVisit>> absentDay : days.entrySet()) {
            LocalDate date = absentDay.getKey().date();
            for (PlannedVisit visit : absentDay.getValue()) {
                int eligible = 0;
                for (DemoCleaner cleaner : data.cleaners()) {
                    if (cleaner.key() == absentDay.getKey().cleanerKey()) {
                        continue;
                    }
                    List<Violation> violations = RULES.check(cleaner.profile(), visit,
                            days.getOrDefault(new CleanerDay(cleaner.key(), date), List.of()), List.of());
                    if (violations.isEmpty()) {
                        eligible++;
                    } else {
                        violations.forEach(violation -> blockers.add(violation.code()));
                    }
                }
                visits++;
                withATuuraaja += eligible >= 1 ? 1 : 0;
                withTwoOrMore += eligible >= 2 ? 1 : 0;
            }
        }

        String counts = "%d of %d visits have a tuuraaja, %d have two or more"
                .formatted(withATuuraaja, visits, withTwoOrMore);
        assertThat((double) withATuuraaja / visits).as(counts).isBetween(0.75, 0.90);
        assertThat((double) withTwoOrMore / visits).as(counts).isGreaterThanOrEqualTo(0.30);
        // CLEANER_ABSENT is left out: only an absence triggers it, and here the absence is the cleaner left out.
        assertThat(blockers).contains(OVERLAP, OUTSIDE_WORKING_HOURS, MAX_MINUTES_EXCEEDED, PET_RESTRICTION);
    }

    /** Each cleaner's visits on each weekday from today through the next four weeks. */
    private static Map<CleanerDay, List<PlannedVisit>> nextFourWeeks(DemoData data, LocalDate today) {
        Map<CleanerDay, List<PlannedVisit>> days = new HashMap<>();
        for (DemoVisit visit : data.visits()) {
            boolean weekday = visit.date().getDayOfWeek().getValue() <= DayOfWeek.FRIDAY.getValue();
            if (weekday && !visit.date().isBefore(today) && visit.date().isBefore(today.plusWeeks(4))) {
                DemoCustomer customer = data.customers().get(visit.customerKey());
                days.computeIfAbsent(new CleanerDay(visit.assignedCleanerKey(), visit.date()), key -> new ArrayList<>())
                        .add(new PlannedVisit(visit.date(), visit.startTime(), visit.durationMinutes(),
                                customer.location(), customer.pets()));
            }
        }
        return days;
    }

}
