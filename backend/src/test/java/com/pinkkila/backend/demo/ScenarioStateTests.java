package com.pinkkila.backend.demo;

import com.jayway.jsonpath.JsonPath;
import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The state behind the "Kokeile näin" hint where it isn't the reviewer's straight path ({@link DemoScenarioTests}
 * follows that): it needs Aino's absence on the scenario date, it waits for her later open visits too, and it goes by
 * her as the vakiosiivooja. The visits are cancelled to get to "completed" quickly. Each test writes the demo data
 * with a reset inside its transaction, which is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
class ScenarioStateTests {

    /** A Tuesday afternoon, so the scenario date is today. */
    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 1);

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private MutableClock clock;
    @Autowired
    private DemoDataService demoDataService;
    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void freshDemoOnTuesday() {
        clock.set(TUESDAY.atTime(16, 0));
        demoDataService.reset("test");
    }

    @Test
    void anAbsenceThatStartsAfterTheScenarioDateLeavesItNotStarted() throws Exception {
        reportAbsence("Aino", TUESDAY.plusDays(1), TUESDAY.plusDays(1));

        assertThat(state()).isEqualTo("NOT_STARTED");
    }

    @Test
    void aLongerAbsenceStaysInProgressUntilHerLaterVisitsAreHandledToo() throws Exception {
        // Tuesday to Monday: she has regular customers on four weekdays, so later days have open visits too.
        reportAbsence("Aino", TUESDAY, TUESDAY.plusDays(6));
        openVisits().stream().filter(visit -> visit.get("date").equals(TUESDAY.toString())).forEach(this::cancel);

        assertThat(openVisits()).isNotEmpty()
                .allSatisfy(visit -> assertThat((String) visit.get("date")).isGreaterThan(TUESDAY.toString()));
        assertThat(state()).isEqualTo("IN_PROGRESS");

        openVisits().forEach(this::cancel);
        assertThat(state()).isEqualTo("COMPLETED");
    }

    @Test
    void itGoesByAinoAsTheVakiosiivoojaNotByWhoHasTheVisit() throws Exception {
        reportAbsence("Aino", TUESDAY, TUESDAY);
        List<Map<String, Object>> ainosVisits = openVisits();
        Map<String, Object> liisasVisit = ainosVisits.getFirst();
        reassign(liisasVisit, "Bea");
        ainosVisits.stream().skip(1).forEach(this::cancel);
        assertThat(state()).isEqualTo("COMPLETED");

        // Another cleaner's open visits are not the example's.
        reportAbsence("Carita", TUESDAY, TUESDAY);
        assertThat(openVisits()).isNotEmpty();
        assertThat(state()).isEqualTo("COMPLETED");

        // Bea took Liisa's visit and falls ill too: the visit is Aino's again to worry about.
        reportAbsence("Bea", TUESDAY, TUESDAY);
        assertThat(openVisits()).extracting(visit -> visit.get("id")).contains(liisasVisit.get("id"));
        assertThat(state()).isEqualTo("IN_PROGRESS");
    }

    private String state() throws UnsupportedEncodingException {
        return JsonPath.read(body(mvc.get().uri("/api/demo/scenario").exchange()), "$.state");
    }

    private void reportAbsence(String firstName, LocalDate start, LocalDate end) {
        MvcTestResult result = mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cleanerId": %d, "startDate": "%s", "endDate": "%s", "type": "SICK_LEAVE"}
                        """.formatted(cleanerId(firstName), start, end))
                .exchange();
        assertThat(result).hasStatus(HttpStatus.CREATED);
    }

    /** Every open visit from today on, by date and start time: id, version and date are what these tests use. */
    private List<Map<String, Object>> openVisits() throws UnsupportedEncodingException {
        return JsonPath.read(body(mvc.get().uri("/api/open-visits").exchange()), "$.visits[*]");
    }

    private void reassign(Map<String, Object> visit, String firstName) {
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reassign", visit.get("id"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": %d}".formatted(cleanerId(firstName), visit.get("version")))
                .exchange();
        assertThat(result).hasStatusOk();
    }

    private void cancel(Map<String, Object> visit) {
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/cancel", visit.get("id"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": %d}".formatted(visit.get("version")))
                .exchange();
        assertThat(result).hasStatusOk();
    }

    /** The demo's first names are unique. */
    private long cleanerId(String firstName) {
        return jdbcClient.sql("SELECT id FROM cleaner WHERE first_name = :firstName")
                .param("firstName", firstName)
                .query(Long.class)
                .single();
    }

    private static String body(MvcTestResult result) throws UnsupportedEncodingException {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

}
