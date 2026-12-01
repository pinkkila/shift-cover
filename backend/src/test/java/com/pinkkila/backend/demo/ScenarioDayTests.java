package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.ScheduleRules;
import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.scheduling.ViolationCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.pinkkila.backend.demo.ScenarioDay.AINO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rule-level half of the demo script: with Aino absent, each of her four visits leads to its own branch, and
 * Bea has the history at Liisa's. The ranking itself (who comes first) is proven through the API in milestone 2.
 */
class ScenarioDayTests {

    private static final ScheduleRules RULES = new ScheduleRules();

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);

    private DemoData data;
    private Map<TemplateDays.Day, List<TemplateDays.Placed>> days;
    private List<TemplateDays.Placed> ainosDay;

    @BeforeEach
    void planTheScenarioDay() {
        data = DemoDataPlanner.plan(MONDAY);
        days = TemplateDays.of(data, MONDAY);
        ainosDay = days.get(new TemplateDays.Day(AINO, MONDAY));
    }

    @Test
    void ainoHasFourVisitsOneWithTheKeyAtTheOfficeAndEveryoneElseAtLeastTwo() {
        assertThat(ainosDay).hasSize(4);
        assertThat(ainosDay).extracting(placed -> data.customers().get(placed.contract().customerKey()).keyHandling())
                .contains(KeyHandling.AT_OFFICE);
        assertThat(data.cleaners()).filteredOn(cleaner -> cleaner.key() != AINO).allSatisfy(cleaner ->
                assertThat(TemplateDays.visits(days, cleaner.key(), MONDAY)).hasSizeGreaterThanOrEqualTo(2));
    }

    @Test
    void visit1OnlyBeaIsFree() {
        assertThat(allowed(outcomes(ainosVisit(1)))).containsExactly("Bea");
    }

    @Test
    void beaDidLiisasVisitsFourAndSixWeeksAgoAndAinoDidOrWillDoAllTheOthers() {
        int liisa = ainosDay.getFirst().contract().customerKey();
        TreeMap<LocalDate, String> doneBy = new TreeMap<>();
        data.visits().stream().filter(visit -> visit.customerKey() == liisa).forEach(visit ->
                doneBy.put(visit.date(), data.cleaners().get(visit.assignedCleanerKey()).firstName()));

        assertThat(data.customers().get(liisa).firstName()).isEqualTo("Liisa");
        assertThat(doneBy.headMap(MONDAY)).containsExactly(
                Map.entry(MONDAY.minusWeeks(6), "Bea"),
                Map.entry(MONDAY.minusWeeks(4), "Bea"),
                Map.entry(MONDAY.minusWeeks(2), "Aino"));
        assertThat(doneBy.tailMap(MONDAY).values()).isNotEmpty().containsOnly("Aino");
    }

    @Test
    void visit2TheClosestCleanerHasNoDogsAndOnlyDaniFartherAwayIsFree() {
        Map<String, List<ViolationCode>> outcomes = outcomes(ainosVisit(2));

        assertThat(outcomes.get("Eero")).containsExactly(ViolationCode.PET_RESTRICTION);
        assertThat(allowed(outcomes)).containsExactly("Dani");
    }

    @Test
    void visit3CaritaWouldGoOverHerMaximumAndOnlyDaniFartherAwayIsFree() {
        Map<String, List<ViolationCode>> outcomes = outcomes(ainosVisit(3));

        assertThat(outcomes.get("Carita")).containsExactly(ViolationCode.MAX_MINUTES_EXCEEDED);
        assertThat(allowed(outcomes)).containsExactly("Dani");
    }

    @Test
    void visit4NobodyCanTakeIt() {
        assertThat(allowed(outcomes(ainosVisit(4)))).isEmpty();
    }

    private PlannedVisit ainosVisit(int number) {
        return ainosDay.get(number - 1).visit();
    }

    /** For every cleaner except Aino: what blocks them from taking the visit on top of their own day. */
    private Map<String, List<ViolationCode>> outcomes(PlannedVisit visit) {
        Map<String, List<ViolationCode>> outcomes = new LinkedHashMap<>();
        for (DemoCleaner cleaner : data.cleaners()) {
            if (cleaner.key() != AINO) {
                outcomes.put(cleaner.firstName(), RULES.check(cleaner.profile(), visit,
                        TemplateDays.visits(days, cleaner.key(), MONDAY), List.of())
                        .stream().map(Violation::code).toList());
            }
        }
        return outcomes;
    }

    private static List<String> allowed(Map<String, List<ViolationCode>> outcomes) {
        return outcomes.entrySet().stream().filter(entry -> entry.getValue().isEmpty()).map(Map.Entry::getKey)
                .toList();
    }

}
