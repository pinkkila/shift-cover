package com.pinkkila.backend.cleaner;

import com.pinkkila.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import java.time.LocalTime;

import static com.pinkkila.backend.ConstraintAssertions.CHECK_VIOLATION;
import static com.pinkkila.backend.ConstraintAssertions.assertViolates;
import static com.pinkkila.backend.TestData.cleaner;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import(TestcontainersConfiguration.class)
class CleanerRepositoryTests {

    @Autowired
    private CleanerRepository cleaners;

    @Test
    void aCleanerRoundTripsWithTheRestrictions() {
        Cleaner saved = cleaners.save(cleaner(RestrictionType.NO_DOGS, RestrictionType.NO_CATS));

        Cleaner loaded = cleaners.findById(saved.id()).orElseThrow();

        assertThat(loaded).isEqualTo(saved);
        assertThat(loaded.restrictions()).extracting(CleanerRestriction::type)
                .containsExactlyInAnyOrder(RestrictionType.NO_DOGS, RestrictionType.NO_CATS);
    }

    @Test
    void workEndingWhenItStartsIsRejected() {
        assertViolates(CHECK_VIOLATION, "ck_cleaner_working_hours",
                () -> cleaners.save(cleaner(LocalTime.of(16, 0), LocalTime.of(16, 0))));
    }

}
