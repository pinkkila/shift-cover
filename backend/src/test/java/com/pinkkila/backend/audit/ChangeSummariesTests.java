package com.pinkkila.backend.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class ChangeSummariesTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);

    @ParameterizedTest(name = "{0} visits: {1}")
    @CsvSource(delimiter = '|', value = {
            "4 | Poissaolo: Aino 30.11.–1.12. Avoimiksi merkittiin 4 käyntiä.",
            "1 | Poissaolo: Aino 30.11.–1.12. Avoimeksi merkittiin 1 käynti.",
            "0 | Poissaolo: Aino 30.11.–1.12. Ei käyntejä poissaolon aikana."})
    void anAbsenceSaysHowManyVisitsItLeftOpen(int visits, String summary) {
        assertThat(ChangeSummaries.absenceReported("Aino", MONDAY, MONDAY.plusDays(1), visits)).isEqualTo(summary);
    }

    @Test
    void aOneDayAbsenceHasOneDate() {
        assertThat(ChangeSummaries.absenceReported("Aino", MONDAY, MONDAY, 4))
                .isEqualTo("Poissaolo: Aino 30.11. Avoimiksi merkittiin 4 käyntiä.");
    }

    @Test
    void anAbsenceOverTheNewYearHasBothDates() {
        assertThat(ChangeSummaries.absenceReported("Aino", LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 4), 2))
                .isEqualTo("Poissaolo: Aino 31.12.–4.1. Avoimiksi merkittiin 2 käyntiä.");
    }

    @Test
    void aReassignNamesTheCustomerTheVisitAndTheTuuraajaWithoutInflection() {
        assertThat(ChangeSummaries.visitReassigned("Virtanen", MONDAY, LocalTime.of(8, 30), "Bea", null))
                .isEqualTo("Virtanen ma 30.11. klo 8.30: tuuraajaksi Bea.");
    }

    @Test
    void aMoveNamesTheCustomerAndTheOldAndTheNewTime() {
        assertThat(ChangeSummaries.visitRescheduled("Virtanen", MONDAY, LocalTime.of(12, 45),
                MONDAY.plusDays(1), LocalTime.of(8, 0)))
                .isEqualTo("Virtanen ma 30.11. klo 12.45: siirretty ti 1.12. klo 8.00.");
    }

    @Test
    void aCancelNamesTheCustomerAndTheVisitsTime() {
        assertThat(ChangeSummaries.visitCancelled("Virtanen", MONDAY, LocalTime.of(12, 45)))
                .isEqualTo("Virtanen ma 30.11. klo 12.45: peruttu.");
    }

    @Test
    void aChangedTuuraajaSaysWhoHadTheVisitBefore() {
        assertThat(ChangeSummaries.visitReassigned("Laine", MONDAY.plusDays(1), LocalTime.of(14, 5), "Dani", "Bea"))
                .isEqualTo("Laine ti 1.12. klo 14.05: tuuraajaksi Dani (aiemmin Bea).");
    }

}
