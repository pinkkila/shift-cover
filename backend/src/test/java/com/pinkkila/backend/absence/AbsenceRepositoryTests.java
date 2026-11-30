package com.pinkkila.backend.absence;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import static com.pinkkila.backend.ConstraintAssertions.CHECK_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.EXCLUSION_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.assertViolates;
import static com.pinkkila.backend.TestData.MONDAY;
import static com.pinkkila.backend.TestData.absence;
import static com.pinkkila.backend.TestData.cleaner;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import(TestcontainersConfiguration.class)
class AbsenceRepositoryTests {

    @Autowired
    private AbsenceRepository absences;
    @Autowired
    private CleanerRepository cleaners;

    private Cleaner cleaner;
    private Cleaner otherCleaner;

    @BeforeEach
    void saveTheCleaners() {
        cleaner = cleaners.save(cleaner());
        otherCleaner = cleaners.save(cleaner());
    }

    @Test
    void anAbsenceRoundTrips() {
        Absence saved = absences.save(absence(cleaner, MONDAY, MONDAY.plusDays(1)));

        assertThat(absences.findById(saved.id())).contains(saved);
    }

    @Test
    void fourteenDaysIsAllowed() {
        absences.save(absence(cleaner, MONDAY, MONDAY.plusDays(13)));
    }

    @Test
    void fifteenDaysIsRejected() {
        assertViolates(CHECK_VIOLATION, "ck_absence_range",
                () -> absences.save(absence(cleaner, MONDAY, MONDAY.plusDays(14))));
    }

    @Test
    void anEndBeforeTheStartIsRejected() {
        assertViolates(CHECK_VIOLATION, "ck_absence_range",
                () -> absences.save(absence(cleaner, MONDAY, MONDAY.minusDays(1))));
    }

    @Test
    void anOverlappingAbsenceForTheSameCleanerIsRejected() {
        absences.save(absence(cleaner, MONDAY, MONDAY.plusDays(1)));

        // The ranges share one day: both ends are inclusive.
        assertViolates(EXCLUSION_VIOLATION, "ex_absence_cleaner_overlap",
                () -> absences.save(absence(cleaner, MONDAY.plusDays(1), MONDAY.plusDays(2))));
    }

    @Test
    void anAdjacentAbsenceIsAllowed() {
        absences.save(absence(cleaner, MONDAY, MONDAY.plusDays(1)));

        absences.save(absence(cleaner, MONDAY.plusDays(2), MONDAY.plusDays(3)));
    }

    @Test
    void theSameRangeForAnotherCleanerIsAllowed() {
        absences.save(absence(cleaner, MONDAY, MONDAY.plusDays(1)));

        absences.save(absence(otherCleaner, MONDAY, MONDAY.plusDays(1)));
    }

}
