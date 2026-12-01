package com.pinkkila.backend.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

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

}
