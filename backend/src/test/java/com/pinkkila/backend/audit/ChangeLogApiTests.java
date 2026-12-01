package com.pinkkila.backend.audit;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestData;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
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

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code GET /api/events} through the whole stack: the JSON contract the frontend's schema checks. The query itself
 * is tested in {@link ChangeLogQueryTests}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
class ChangeLogApiTests {

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private MutableClock clock;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private ChangeEventRepository changeEvents;

    /** Dates as "YYYY-MM-DD" and the time as "HH:mm", the clock's wall-clock time, like every time in the API. */
    @Test
    void aReportedAbsenceIsInTheLogWithItsTimeSummaryAndDay() {
        changeEvents.deleteAll();
        clock.set(LocalDateTime.of(2026, 12, 1, 16, 5));
        Cleaner iida = cleaners.save(TestData.cleanerNamed("Iida"));
        assertThat(mvc.post().uri("/api/absences").contentType(MediaType.APPLICATION_JSON).content("""
                {"cleanerId": %d, "startDate": "2026-12-02", "endDate": "2026-12-03", "type": "SICK_LEAVE"}
                """.formatted(iida.id())).exchange()).hasStatus(HttpStatus.CREATED);
        long eventId = changeEvents.findAll().getFirst().id();

        MvcTestResult result = mvc.get().uri("/api/events").exchange();

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"events": [{"id": %d, "createdDate": "2026-12-01", "createdTime": "16:05",
                             "summary": "Poissaolo: Iida 2.12.–3.12. Ei käyntejä poissaolon aikana.",
                             "boardDate": "2026-12-02"}]}
                """.formatted(eventId));
    }

}
