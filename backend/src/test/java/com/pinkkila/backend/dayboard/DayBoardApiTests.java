package com.pinkkila.backend.dayboard;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The whole stack against the demo data that the startup reset wrote for Monday 30.11.2026. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
class DayBoardApiTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private MutableClock clock;

    @BeforeEach
    void mondayMorning() {
        clock.set(MONDAY.atTime(10, 0));
    }

    @Test
    void theScenarioDateHasAllSevenCleanersAndAinosFourVisits() {
        MvcTestResult result = mvc.get().uri("/api/day?date=2026-11-30").exchange();

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().extractingPath("$.date").isEqualTo("2026-11-30");
        assertThat(result).bodyJson().extractingPath("$.cleaners[*].firstName")
                .isEqualTo(List.of("Aino", "Bea", "Carita", "Dani", "Eero", "Fanni", "Greta"));
        assertThat(result).bodyJson().extractingPath("$.cleaners[0].visits").asArray().hasSize(4);
        // Times are "HH:mm" strings, a fixed contract for the frontend's Zod schemas (decision 8).
        assertThat(result).bodyJson().extractingPath("$.cleaners[0].visits[0]").asMap()
                .containsEntry("version", 0)
                .containsEntry("date", "2026-11-30")
                .containsEntry("startTime", "08:00")
                .containsEntry("endTime", "09:30")
                .containsEntry("status", "SCHEDULED")
                .containsEntry("substitute", false)
                .containsEntry("customer", Map.of(
                        "firstName", "Liisa", "lastName", "Virtanen",
                        "streetAddress", "Esimerkkikuja 4", "postalCode", "00560", "city", "Helsinki",
                        "keyHandling", "AT_OFFICE", "notes", "Imuri eteisen kaapissa.", "pets", List.of("DOG")));
        assertThat(result).bodyJson().extractingPath("$.cleaners[0].visits[0].assignedCleaner.firstName")
                .isEqualTo("Aino");
        assertThat(result).bodyJson().extractingPath("$.cleaners[0].visits[0].regularCleaner.firstName")
                .isEqualTo("Aino");
        assertThat(result).bodyJson().extractingPath("$.cleaners[0].absent").isEqualTo(false);
        assertThat(result).bodyJson().extractingPath("$.past").isEqualTo(false);
    }

    /** "Past" is by the day, not the hour: late in the afternoon, today's board can still be changed. */
    @ParameterizedTest(name = "{0} at 16:00 on Mon 30.11.: past = {1}")
    @CsvSource({"2026-11-27, true", "2026-11-29, true", "2026-11-30, false", "2026-12-01, false"})
    void aDateBeforeTodayIsPast(String date, boolean past) {
        clock.set(MONDAY.atTime(16, 0));

        MvcTestResult result = mvc.get().uri("/api/day?date={date}", date).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.past").isEqualTo(past);
    }

    @Test
    void aWeekendDateHasTheCleanersButNoVisits() {
        MvcTestResult result = mvc.get().uri("/api/day?date=2026-12-05").exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.cleaners").asArray().hasSize(7);
        assertThat(result).bodyJson().extractingPath("$.cleaners[*].visits[*]").asArray().isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "30.11.2026", "2026-11-31"})
    void aDateThatIsNotAnIsoDateIsMalformed(String date) {
        MvcTestResult result = mvc.get().uri("/api/day?date={date}", date).exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("MALFORMED_REQUEST");
    }
    
}
