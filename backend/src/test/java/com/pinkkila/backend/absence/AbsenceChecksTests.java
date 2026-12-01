package com.pinkkila.backend.absence;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.shared.ClockConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.pinkkila.backend.scheduling.ViolationCode.DATE_IN_PAST;
import static com.pinkkila.backend.scheduling.ViolationCode.INVALID_ABSENCE_RANGE;
import static org.assertj.core.api.Assertions.assertThat;

class AbsenceChecksTests {

    /** Tuesday 1.12. at 16:00. The checks take only the date, so an absence can still start today. */
    private static final LocalDate TODAY =
            LocalDate.now(new MutableClock(LocalDateTime.of(2026, 12, 1, 16, 0), ClockConfig.ZONE));

    // The messages are the main plan's texts.
    private static final Violation PAST = new Violation(DATE_IN_PAST, "Mennyttä päivää ei voi muuttaa");
    private static final Violation BAD_RANGE =
            new Violation(INVALID_ABSENCE_RANGE, "Tarkista poissaolon päivät (enintään 14 päivää)");

    @ParameterizedTest(name = "from today + {0} to today + {1} days")
    @CsvSource({"0, 0", "0, 13", "1, 14"})
    void anAbsenceOfOneTo14DaysFromTodayOnIsAllowed(int startDays, int endDays) {
        assertThat(AbsenceChecks.report(TODAY.plusDays(startDays), TODAY.plusDays(endDays), TODAY)).isEmpty();
    }

    @ParameterizedTest(name = "from today + {0} to today + {1} days")
    @CsvSource({"0, 14", "0, -1", "5, 4"})
    void anAbsenceOver14DaysOrEndingBeforeItStartsIsRejected(int startDays, int endDays) {
        assertThat(AbsenceChecks.report(TODAY.plusDays(startDays), TODAY.plusDays(endDays), TODAY))
                .containsExactly(BAD_RANGE);
    }

    @Test
    void anAbsenceThatStartedYesterdayIsInThePast() {
        assertThat(AbsenceChecks.report(TODAY.minusDays(1), TODAY, TODAY)).containsExactly(PAST);
    }

    @Test
    void bothViolationsComeInAFixedOrder() {
        assertThat(AbsenceChecks.report(TODAY.minusDays(1), TODAY.plusDays(14), TODAY))
                .containsExactly(PAST, BAD_RANGE);
    }

}
