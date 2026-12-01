package com.pinkkila.backend.visit;

import com.jayway.jsonpath.JsonPath;
import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestData;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.cleaner.CleanerRestriction;
import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.customer.PetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code GET /api/visits/{id}/substitutes} through the whole stack, on a hand-made day. The demo data's seven
 * cleaners are candidates too, so the assertions look only at the hand-made cleaners, whose names the demo doesn't
 * use. Each test runs in a transaction that is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
class SubstitutesApiTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final Set<String> HAND_MADE = Set.of("Iida", "Juho", "Kalle", "Leena");
    /** Liisa's home, where TestData puts every customer. Homes lie due north of it. */
    private static final double LAT = 60.17;
    private static final double LON = 24.94;
    private static final double KM_PER_DEGREE_OF_LATITUDE = 6371.0 * Math.PI / 180;

    @Autowired
    private MockMvcTester mvc;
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

    private Cleaner iida;
    private Cleaner juho;
    private Contract liisasContract;

    /**
     * Tuesday at 16:00. Liisa has a dog, and Iida is her vakiosiivooja. Juho lives 3 km away and has stood in at
     * Liisa's twice (a third time was cancelled); Kalle lives 1 km away and has never been there; Leena is the
     * closest but doesn't take homes with a dog.
     */
    @BeforeEach
    void liisasNeighbourhood() {
        clock.set(TUESDAY.atTime(16, 0));
        iida = cleaners.save(cleanerLivingNorth("Iida", 5));
        juho = cleaners.save(cleanerLivingNorth("Juho", 3));
        cleaners.save(cleanerLivingNorth("Kalle", 1));
        cleaners.save(cleanerLivingNorth("Leena", 0.5, RestrictionType.NO_DOGS));
        Customer liisa = customers.save(TestData.customerNamed("Liisa", "Testinen", PetType.DOG));
        liisasContract = contracts.save(TestData.contract(liisa, iida));
        visits.save(TestData.visit(liisasContract, juho, TUESDAY.minusWeeks(4), LocalTime.of(10, 0), 120));
        visits.save(TestData.visit(liisasContract, juho, TUESDAY.minusWeeks(3), LocalTime.of(10, 0), 120)
                .withStatus(VisitStatus.CANCELLED));
        visits.save(TestData.visit(liisasContract, juho, TUESDAY.minusWeeks(2), LocalTime.of(10, 0), 120));
    }

    @Test
    void anOpenVisitGetsTheEligibleBestFirstWithTheirReasonsAndTheBlockedWithWhy() throws Exception {
        Visit open = visits.save(openVisit(TUESDAY));

        MvcTestResult result = mvc.get().uri("/api/visits/{id}/substitutes", open.id()).exchange();

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        // Juho's history outweighs Kalle's shorter trip. Iida is the vakiosiivooja, so she isn't offered.
        assertThat(handMade(result, "$.eligible[*].cleaner.firstName")).containsExactly("Juho", "Kalle");
        assertThat(handMade(result, "$.blocked[*].cleaner.firstName")).containsExactly("Leena");
        assertThat(result).bodyJson().extractingPath("$.eligible[?(@.cleaner.firstName == 'Juho')].reasons[*]")
                .asArray().containsExactly(
                        Map.of("code", "VISITED_BEFORE", "text", "Käynyt asiakkaalla 2 kertaa"),
                        Map.of("code", "DISTANCE", "text", "3,0 km kotoa"),
                        Map.of("code", "DAY_LOAD", "text", "Ei muita käyntejä samana päivänä"));
        assertThat(result).bodyJson().extractingPath("$.blocked[?(@.cleaner.firstName == 'Leena')].blockers[*]")
                .asArray().containsExactly(Map.of("code", "PET_RESTRICTION", "message", "Ei koirakohteita"));
        // The score only orders the list; the supervisor sees the reasons.
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain("score");
    }

    @Test
    void aVisitWithATuuraajaGetsSuggestionsWithoutItsTuuraajaOrItsVakiosiivooja() throws Exception {
        Visit byJuho = visits.save(TestData.visit(liisasContract, juho, TUESDAY, LocalTime.of(10, 0), 120));

        MvcTestResult result = mvc.get().uri("/api/visits/{id}/substitutes", byJuho.id()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(handMade(result, "$.eligible[*].cleaner.firstName")).containsExactly("Kalle");
        assertThat(handMade(result, "$.blocked[*].cleaner.firstName")).containsExactly("Leena");
    }

    @Test
    void anUnknownVisitIsNotFound() {
        MvcTestResult result = mvc.get().uri("/api/visits/{id}/substitutes", Long.MAX_VALUE).exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    }

    @Test
    void aVisitWithItsVakiosiivoojaNeedsNoSubstitute() {
        Visit scheduled = visits.save(TestData.visit(liisasContract, iida, TUESDAY, LocalTime.of(10, 0), 120));

        assertRuleViolation(scheduled, "NO_SUBSTITUTE_NEEDED",
                "Käynnillä on vakiosiivooja, eikä tuuraajaa tarvita");
    }

    @Test
    void aCancelledVisitCantBeChanged() {
        Visit cancelled = visits.save(openVisit(TUESDAY).withStatus(VisitStatus.CANCELLED));

        assertRuleViolation(cancelled, "VISIT_CANCELLED", "Peruttua käyntiä ei voi muuttaa");
    }

    @Test
    void yesterdaysOpenVisitIsInThePast() {
        Visit yesterday = visits.save(openVisit(MONDAY));

        assertRuleViolation(yesterday, "DATE_IN_PAST", "Mennyttä päivää ei voi muuttaa");
    }

    @Test
    void anIdThatIsNotANumberIsMalformed() {
        MvcTestResult result = mvc.get().uri("/api/visits/abc/substitutes").exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("MALFORMED_REQUEST");
    }

    private void assertRuleViolation(Visit visit, String code, String message) {
        MvcTestResult result = mvc.get().uri("/api/visits/{id}/substitutes", visit.id()).exchange();

        assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("RULE_VIOLATION");
        assertThat(result).bodyJson().extractingPath("$.violations").asArray()
                .containsExactly(Map.of("code", code, "message", message));
    }

    /** Iida's visit at Liisa's, 10:00-12:00, left open by her absence. */
    private Visit openVisit(LocalDate date) {
        return TestData.visit(liisasContract, iida, date, LocalTime.of(10, 0), 120)
                .withStatus(VisitStatus.NEEDS_REASSIGNMENT);
    }

    /** The hand-made cleaners' names at the path, in the answer's order. */
    private static List<String> handMade(MvcTestResult result, String path) throws Exception {
        List<String> names = JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
        return names.stream().filter(HAND_MADE::contains).toList();
    }

    private static Cleaner cleanerLivingNorth(String firstName, double km, RestrictionType... restrictions) {
        return new Cleaner(null, firstName, "Testinen", LAT + km / KM_PER_DEGREE_OF_LATITUDE, LON,
                LocalTime.of(7, 30), LocalTime.of(16, 30), 450,
                Arrays.stream(restrictions).map(CleanerRestriction::new).collect(Collectors.toSet()));
    }

}
