package com.pinkkila.backend.demo;

import com.jayway.jsonpath.JsonPath;
import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.audit.ChangeEventRepository;
import com.pinkkila.backend.visit.VisitRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The demo script through the API, the way a reviewer goes through it: report Aino's absence on the scenario date,
 * then open her four visits in time order and give each one that has a tuuraaja to its top suggestion, and move the
 * one nobody can take to her first free time. Every branch must still be there when the reviewer gets to it, and the
 * state behind the "Kokeile näin" hint follows each step. Each test writes the demo data with a reset inside its
 * transaction, which is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
class DemoScenarioTests {

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private MutableClock clock;
    @Autowired
    private DemoDataService demoDataService;
    @Autowired
    private VisitRepository visits;
    @Autowired
    private ChangeEventRepository changeEvents;

    /**
     * On Tuesday at 16.00 the scenario date is today, and every one of Aino's visits has already started; on Saturday
     * it is the next Monday.
     */
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-01T16:00", "2026-12-05T10:00"})
    void eachOfAinosVisitsShowsItsBranchInTheOrderAReviewerGoesThroughThem(LocalDateTime now) throws Exception {
        clock.set(now);
        demoDataService.reset("test");
        String date = JsonPath.read(body(mvc.get().uri("/api/demo/scenario").exchange()), "$.date");
        assertThat(state()).isEqualTo("NOT_STARTED");
        String board = body(mvc.get().uri("/api/day?date={date}", date).exchange());
        Map<String, Integer> cleanerIds = cleanerIds(board);

        // Aino has four visits and everyone else at least two, so nobody's row is empty.
        assertThat(visitCount(board, "Aino")).isEqualTo(4);
        assertThat(cleanerIds.keySet()).filteredOn(name -> !name.equals("Aino"))
                .allSatisfy(name -> assertThat(visitCount(board, name)).isGreaterThanOrEqualTo(2));

        MvcTestResult absence = mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cleanerId": %d, "startDate": "%s", "endDate": "%s", "type": "SICK_LEAVE"}
                        """.formatted(cleanerIds.get("Aino"), date, date))
                .exchange();
        assertThat(absence).hasStatus(HttpStatus.CREATED);
        assertThat(absence).bodyJson().extractingPath("$.affectedVisits").asArray().hasSize(4);
        assertThat(state()).isEqualTo("IN_PROGRESS");

        // The Avoimet käynnit panel: her four visits by time, one with the key at the office.
        MvcTestResult openVisits = mvc.get().uri("/api/open-visits").exchange();
        assertThat(openVisits).bodyJson().extractingPath("$.visits[*].startTime").asArray()
                .containsExactly("08:00", "10:30", "12:45", "15:30");
        assertThat(openVisits).bodyJson().extractingPath("$.visits[*].customer.keyHandling").asArray()
                .contains("AT_OFFICE");
        List<Integer> ids = JsonPath.read(body(openVisits), "$.visits[*].id");
        List<Integer> versions = JsonPath.read(body(openVisits), "$.visits[*].version");

        // Visit 1: Bea has been there before and comes first, ahead of Dani, who is farther away.
        MvcTestResult visit1 = substitutes(ids.get(0));
        assertThat(visit1).bodyJson().extractingPath("$.eligible[*].cleaner.firstName").asArray()
                .containsExactly("Bea", "Dani");
        assertThat(visit1).bodyJson().extractingPath("$.eligible[0].reasons[*]").asArray().containsExactly(
                Map.of("code", "VISITED_BEFORE", "text", "Käynyt asiakkaalla 2 kertaa"),
                Map.of("code", "DISTANCE", "text", "2,8 km kotoa"),
                Map.of("code", "DAY_LOAD", "text", "2 muuta käyntiä samana päivänä"));
        assertThat(visit1).bodyJson().extractingPath("$.eligible[1].reasons[*]").asArray().containsExactly(
                Map.of("code", "DISTANCE", "text", "7,6 km kotoa"),
                Map.of("code", "DAY_LOAD", "text", "2 muuta käyntiä samana päivänä"));
        reassign(ids.get(0), versions.get(0), cleanerIds.get("Bea"));

        // Visit 2: Eero lives next to it but takes no homes with a dog, so only Dani is left.
        MvcTestResult visit2 = substitutes(ids.get(1));
        assertThat(visit2).bodyJson().extractingPath("$.eligible[*].cleaner.firstName").asArray()
                .containsExactly("Dani");
        assertThat(blockers(visit2, "Eero")).containsExactly("PET_RESTRICTION");
        reassign(ids.get(1), versions.get(1), cleanerIds.get("Dani"));

        // Visit 3: nobody can take it, so it has to be moved; it stays open until then.
        MvcTestResult visit3 = substitutes(ids.get(2));
        assertThat(visit3).bodyJson().extractingPath("$.eligible").asArray().isEmpty();
        assertThat(visit3).bodyJson().extractingPath("$.blocked[*].cleaner.firstName").asArray()
                .containsExactly("Bea", "Carita", "Dani", "Eero", "Fanni", "Greta");

        // Visit 4: Carita would go over the maximum minutes, so Eero, farther away, is the one.
        MvcTestResult visit4 = substitutes(ids.get(3));
        assertThat(visit4).bodyJson().extractingPath("$.eligible[*].cleaner.firstName").asArray()
                .containsExactly("Eero");
        assertThat(blockers(visit4, "Carita")).containsExactly("MAX_MINUTES_EXCEEDED");
        reassign(ids.get(3), versions.get(3), cleanerIds.get("Eero"));

        assertThat(mvc.get().uri("/api/open-visits").exchange()).bodyJson().extractingPath("$.visits[*].id")
                .asArray().containsExactly(ids.get(2));
        assertThat(state()).isEqualTo("IN_PROGRESS");

        // Visit 3, moved: Aino's free times, never on the scenario date, when she is away; the first one is taken.
        MvcTestResult options = mvc.get().uri("/api/visits/{id}/reschedule-options", ids.get(2)).exchange();
        assertThat(options).hasStatusOk();
        List<String> slotDates = JsonPath.read(body(options), "$.slots[*].date");
        assertThat(slotDates).hasSize(6).doesNotContain(date);
        Map<String, String> first = JsonPath.read(body(options), "$.slots[0]");
        MvcTestResult moved = mvc.post().uri("/api/visits/{id}/reschedule", ids.get(2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\": \"%s\", \"startTime\": \"%s\", \"version\": %d}"
                        .formatted(first.get("date"), first.get("startTime"), versions.get(2)))
                .exchange();
        assertThat(moved).hasStatusOk();
        assertThat(moved).bodyJson().extractingPath("$.assignedCleaner.id").isEqualTo(cleanerIds.get("Aino"));

        assertThat(mvc.get().uri("/api/open-visits").exchange()).bodyJson().extractingPath("$.visits")
                .asArray().isEmpty();
        assertThat(state()).isEqualTo("COMPLETED");

        // "Nollaa demo": the script starts over, and the old IDs are gone.
        assertThat(mvc.post().uri("/api/demo/reset").exchange()).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(state()).isEqualTo("NOT_STARTED");
        assertThat(mvc.get().uri("/api/visits/{id}/substitutes", ids.get(0)).exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aVisitIdFromBeforeAResetIsNotFoundAndNeverReachesANewVisit() throws Exception {
        clock.set(LocalDateTime.of(2026, 12, 1, 16, 0));
        demoDataService.reset("test");
        String board = body(mvc.get().uri("/api/day?date=2026-12-01").exchange());
        int staleVisitId = JsonPath.<List<Integer>>read(board,
                "$.cleaners[?(@.firstName == 'Aino')].visits[0].id").getFirst();
        int staleBeaId = cleanerIds(board).get("Bea");

        demoDataService.reset("test");

        // A browser tab from before the reset still sends the old IDs.
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reassign", staleVisitId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": 0}".formatted(staleBeaId))
                .exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail")
                .isEqualTo("Pyydettyä tietoa ei löytynyt. Demo on ehkä nollattu.");
        assertThat(visits.existsById((long) staleVisitId)).isFalse();
        assertThat(changeEvents.count()).isZero();
    }

    private String state() throws UnsupportedEncodingException {
        return JsonPath.read(body(mvc.get().uri("/api/demo/scenario").exchange()), "$.state");
    }

    private MvcTestResult substitutes(int visitId) {
        MvcTestResult result = mvc.get().uri("/api/visits/{id}/substitutes", visitId).exchange();
        assertThat(result).hasStatusOk();
        return result;
    }

    private void reassign(int visitId, int version, int cleanerId) {
        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reassign", visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": %d}".formatted(cleanerId, version))
                .exchange();
        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.assignedCleaner.id").isEqualTo(cleanerId);
    }

    private static List<String> blockers(MvcTestResult result, String firstName) throws UnsupportedEncodingException {
        return JsonPath.read(body(result), "$.blocked[?(@.cleaner.firstName == '%s')].blockers[*].code"
                .formatted(firstName));
    }

    /** The board's cleaners by first name. The demo's first names are unique. */
    private static Map<String, Integer> cleanerIds(String board) {
        List<Map<String, Object>> cleaners = JsonPath.read(board, "$.cleaners[*]");
        return cleaners.stream().collect(Collectors.toMap(cleaner -> (String) cleaner.get("firstName"),
                cleaner -> (Integer) cleaner.get("id")));
    }

    private static int visitCount(String board, String firstName) {
        List<Integer> ids = JsonPath.read(board, "$.cleaners[?(@.firstName == '%s')].visits[*].id"
                .formatted(firstName));
        return ids.size();
    }

    private static String body(MvcTestResult result) throws UnsupportedEncodingException {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

}
