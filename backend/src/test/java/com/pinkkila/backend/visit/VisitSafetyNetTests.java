package com.pinkkila.backend.visit;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.MutableClockConfiguration;
import com.pinkkila.backend.TestData;
import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.scheduling.ScheduleRules;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * The database's safety net on its own: with the scheduling rules replaced by a stub that allows everything, the
 * service's check lets a double booking through, by reassign or by a move, and only the exclusion constraint stops
 * it. This is the deterministic version of two supervisors booking the same cleaner at the same moment. The demo
 * data is still generated with the real rules: the planners never use this bean.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class VisitSafetyNetTests {

    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 1);

    @MockitoBean
    private ScheduleRules scheduleRules;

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

    @Test
    void aReassignThatGetsPastTheRulesIsStoppedByTheDatabase(CapturedOutput output) {
        clock.set(TUESDAY.atTime(16, 0));
        given(scheduleRules.check(any(), any(), any(), any())).willReturn(List.of());
        Cleaner iida = cleaners.save(TestData.cleanerNamed("Iida"));
        Cleaner kalle = cleaners.save(TestData.cleanerNamed("Kalle"));
        Contract contract = contracts.save(TestData.contract(customers.save(TestData.customer()), iida));
        // Kalle is already booked 10:00-12:00, and Iida's open visit at 10:30 would overlap it.
        visits.save(TestData.visit(contract, kalle, TUESDAY, LocalTime.of(10, 0), 120));
        Visit open = visits.save(TestData.visit(contract, iida, TUESDAY, LocalTime.of(10, 30), 60)
                .withStatus(VisitStatus.NEEDS_REASSIGNMENT));

        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reassign", open.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cleanerId\": %d, \"version\": 0}".formatted(kalle.id()))
                .exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("SCHEDULE_CONFLICT");
        assertThat(output).contains("schedule.conflict.db visitId=%d cleanerId=%d".formatted(open.id(), kalle.id()))
                .containsPattern(" WARN \\[[A-Za-z0-9-]+] .*schedule\\.conflict\\.db");
    }

    @Test
    void aMoveThatGetsPastTheRulesIsStoppedByTheDatabase(CapturedOutput output) {
        clock.set(TUESDAY.atTime(16, 0));
        given(scheduleRules.check(any(), any(), any(), any())).willReturn(List.of());
        Cleaner iida = cleaners.save(TestData.cleanerNamed("Iida"));
        Contract contract = contracts.save(TestData.contract(customers.save(TestData.customer()), iida));
        // Iida is already booked on Thursday 10:00-12:00, and moving her Wednesday visit to 10:30 would overlap it.
        visits.save(TestData.visit(contract, iida, TUESDAY.plusDays(2), LocalTime.of(10, 0), 120));
        Visit wednesdays = visits.save(TestData.visit(contract, iida, TUESDAY.plusDays(1), LocalTime.of(10, 0), 60));

        MvcTestResult result = mvc.post().uri("/api/visits/{id}/reschedule", wednesdays.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\": \"2026-12-03\", \"startTime\": \"10:30\", \"version\": 0}")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("SCHEDULE_CONFLICT");
        assertThat(output)
                .contains("schedule.conflict.db visitId=%d cleanerId=%d".formatted(wednesdays.id(), iida.id()))
                .containsPattern(" WARN \\[[A-Za-z0-9-]+] .*schedule\\.conflict\\.db");
    }

}
