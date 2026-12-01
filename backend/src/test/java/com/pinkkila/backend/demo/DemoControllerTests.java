package com.pinkkila.backend.demo;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
class DemoControllerTests {

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private MutableClock clock;
    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void mondayMorning() {
        clock.set(LocalDate.of(2026, 11, 30).atTime(10, 0));
    }

    @Test
    void onAWeekdayTheScenarioIsAinoTodayAndNotStarted() {
        long ainosId = jdbcClient.sql("SELECT id FROM cleaner WHERE first_name = 'Aino'").query(Long.class).single();

        MvcTestResult result = mvc.get().uri("/api/demo/scenario").exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"cleanerId": %d, "cleanerFirstName": "Aino", "date": "2026-11-30", "state": "NOT_STARTED"}
                """.formatted(ainosId));
    }

    @Test
    void onASaturdayTheScenarioDateIsTheNextMonday() {
        clock.set(LocalDate.of(2026, 12, 5).atTime(10, 0));

        MvcTestResult result = mvc.get().uri("/api/demo/scenario").exchange();

        assertThat(result).bodyJson().extractingPath("$.date").isEqualTo("2026-12-07");
    }

}
