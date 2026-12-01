package com.pinkkila.backend.visit;

import com.pinkkila.backend.MutableClock;
import com.pinkkila.backend.scheduling.Violation;
import com.pinkkila.backend.shared.ClockConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static com.pinkkila.backend.scheduling.ViolationCode.ALREADY_ASSIGNED;
import static com.pinkkila.backend.scheduling.ViolationCode.DATE_IN_PAST;
import static com.pinkkila.backend.scheduling.ViolationCode.NO_SUBSTITUTE_NEEDED;
import static com.pinkkila.backend.scheduling.ViolationCode.SAME_TIME;
import static com.pinkkila.backend.scheduling.ViolationCode.VISIT_CANCELLED;
import static com.pinkkila.backend.scheduling.ViolationCode.VISIT_NOT_OPEN;
import static org.assertj.core.api.Assertions.assertThat;

class VisitChecksTests {

    /**
     * Tuesday 1.12. at 16:00, later than every visit below. The checks take only the date, so a visit at 9:00 today
     * can still be changed in the afternoon.
     */
    private static final LocalDate TODAY =
            LocalDate.now(new MutableClock(LocalDateTime.of(2026, 12, 1, 16, 0), ClockConfig.ZONE));
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate TOMORROW = TODAY.plusDays(1);
    private static final LocalTime NINE = LocalTime.of(9, 0);
    private static final LocalTime ONE_PM = LocalTime.of(13, 0);

    private static final long AINO = 1;
    private static final long BEA = 2;
    private static final long DANI = 3;

    // The messages are the main plan's texts.
    private static final Violation PAST = new Violation(DATE_IN_PAST, "Mennyttä päivää ei voi muuttaa");
    private static final Violation CANCELLED = new Violation(VISIT_CANCELLED, "Peruttua käyntiä ei voi muuttaa");
    private static final Violation NOT_NEEDED =
            new Violation(NO_SUBSTITUTE_NEEDED, "Käynnillä on vakiosiivooja, eikä tuuraajaa tarvita");
    private static final Violation SAME_SUBSTITUTE =
            new Violation(ALREADY_ASSIGNED, "Siivooja hoitaa jo tämän käynnin");
    private static final Violation NOT_OPEN = new Violation(VISIT_NOT_OPEN, "Vain avoimen käynnin voi perua");
    private static final Violation UNCHANGED = new Violation(SAME_TIME, "Käynti on jo tähän aikaan");

    @Test
    void todaysNineOClockVisitCanStillGetASubstituteAtFourPm() {
        Visit open = visit(TODAY, VisitStatus.NEEDS_REASSIGNMENT, AINO, AINO);

        assertThat(VisitChecks.substitutes(open, TODAY)).isEmpty();
        assertThat(VisitChecks.reassign(open, BEA, TODAY)).isEmpty();
    }

    @Test
    void yesterdaysVisitCantBeChanged() {
        Visit open = visit(YESTERDAY, VisitStatus.NEEDS_REASSIGNMENT, AINO, AINO);

        assertThat(VisitChecks.substitutes(open, TODAY)).containsExactly(PAST);
        assertThat(VisitChecks.reassign(open, BEA, TODAY)).containsExactly(PAST);
    }

    @Test
    void aCancelledVisitCantBeChanged() {
        Visit cancelled = visit(TODAY, VisitStatus.CANCELLED, AINO, AINO);

        assertThat(VisitChecks.substitutes(cancelled, TODAY)).containsExactly(CANCELLED);
        assertThat(VisitChecks.reassign(cancelled, BEA, TODAY)).containsExactly(CANCELLED);
    }

    @Test
    void aScheduledVisitWithItsRegularCleanerNeedsNoSubstitute() {
        Visit scheduled = visit(TODAY, VisitStatus.SCHEDULED, AINO, AINO);

        assertThat(VisitChecks.substitutes(scheduled, TODAY)).containsExactly(NOT_NEEDED);
        assertThat(VisitChecks.reassign(scheduled, BEA, TODAY)).containsExactly(NOT_NEEDED);
    }

    /** Aino (1) is the regular cleaner: open with her, with Bea (2) as the substitute, and open after Bea fell ill. */
    @ParameterizedTest(name = "{0}, assigned to cleaner {1}")
    @CsvSource({"NEEDS_REASSIGNMENT, 1", "SCHEDULED, 2", "NEEDS_REASSIGNMENT, 2"})
    void anOpenVisitOrOneWithASubstituteCanGetAnotherCleaner(VisitStatus status, long assignedCleanerId) {
        Visit visit = visit(TODAY, status, assignedCleanerId, AINO);

        assertThat(VisitChecks.substitutes(visit, TODAY)).isEmpty();
        assertThat(VisitChecks.reassign(visit, DANI, TODAY)).isEmpty();
    }

    /** Putting the visit back on its regular cleaner is what reschedule does. */
    @ParameterizedTest(name = "{0}, assigned to cleaner {1}")
    @CsvSource({"NEEDS_REASSIGNMENT, 1", "SCHEDULED, 2"})
    void theRegularCleanerCantBeChosenAsTheSubstitute(VisitStatus status, long assignedCleanerId) {
        Visit visit = visit(TODAY, status, assignedCleanerId, AINO);

        assertThat(VisitChecks.reassign(visit, AINO, TODAY)).containsExactly(NOT_NEEDED);
    }

    /** It would pass every scheduling rule and change nothing. */
    @ParameterizedTest
    @EnumSource(value = VisitStatus.class, names = {"SCHEDULED", "NEEDS_REASSIGNMENT"})
    void theCurrentSubstituteCantBeChosenAgain(VisitStatus status) {
        Visit visit = visit(TODAY, status, BEA, AINO);

        assertThat(VisitChecks.reassign(visit, BEA, TODAY)).containsExactly(SAME_SUBSTITUTE);
    }

    @Test
    void severalViolationsComeInAFixedOrder() {
        Visit cancelledYesterday = visit(YESTERDAY, VisitStatus.CANCELLED, BEA, AINO);

        assertThat(VisitChecks.reassign(cancelledYesterday, AINO, TODAY))
                .containsExactly(PAST, CANCELLED, NOT_NEEDED);
        assertThat(VisitChecks.reassign(cancelledYesterday, BEA, TODAY))
                .containsExactly(PAST, CANCELLED, SAME_SUBSTITUTE);
    }

    // Moving a visit: any visit that isn't past or cancelled, back to its vakiosiivooja

    @Test
    void todaysNineOClockVisitCanStillBeMovedAndCancelledAtFourPm() {
        Visit open = visit(TODAY, VisitStatus.NEEDS_REASSIGNMENT, AINO, AINO);

        assertThat(VisitChecks.rescheduleOptions(open, TODAY)).isEmpty();
        assertThat(VisitChecks.reschedule(open, TOMORROW, NINE, TODAY)).isEmpty();
        assertThat(VisitChecks.cancel(open, TODAY)).isEmpty();
    }

    @Test
    void yesterdaysVisitCantBeMovedOrCancelled() {
        Visit open = visit(YESTERDAY, VisitStatus.NEEDS_REASSIGNMENT, AINO, AINO);

        assertThat(VisitChecks.rescheduleOptions(open, TODAY)).containsExactly(PAST);
        assertThat(VisitChecks.reschedule(open, TOMORROW, NINE, TODAY)).containsExactly(PAST);
        assertThat(VisitChecks.cancel(open, TODAY)).containsExactly(PAST);
    }

    /** Aino (1) is the vakiosiivooja: with her, with Bea (2) as the tuuraaja, open, and open after Bea fell ill. */
    @ParameterizedTest(name = "{0}, assigned to cleaner {1}")
    @CsvSource({"SCHEDULED, 1", "SCHEDULED, 2", "NEEDS_REASSIGNMENT, 1", "NEEDS_REASSIGNMENT, 2"})
    void anyVisitThatIsntCancelledCanBeMoved(VisitStatus status, long assignedCleanerId) {
        Visit visit = visit(TODAY, status, assignedCleanerId, AINO);

        assertThat(VisitChecks.rescheduleOptions(visit, TODAY)).isEmpty();
        assertThat(VisitChecks.reschedule(visit, TOMORROW, ONE_PM, TODAY)).isEmpty();
    }

    @Test
    void aVisitCanBeMovedToTodayButNotToYesterday() {
        Visit tomorrows = visit(TOMORROW, VisitStatus.SCHEDULED, AINO, AINO);

        assertThat(VisitChecks.reschedule(tomorrows, TODAY, ONE_PM, TODAY)).isEmpty();
        assertThat(VisitChecks.reschedule(tomorrows, YESTERDAY, ONE_PM, TODAY)).containsExactly(PAST);
    }

    @Test
    void aPastDayIsReportedOnceEvenWhenTheVisitAndTheNewDateAreBothPast() {
        Visit yesterdays = visit(YESTERDAY, VisitStatus.SCHEDULED, AINO, AINO);

        assertThat(VisitChecks.reschedule(yesterdays, YESTERDAY.minusDays(1), NINE, TODAY)).containsExactly(PAST);
    }

    /** The rules leave the visit out of its own cleaner's day, so its own time would pass them and change nothing. */
    @Test
    void theVisitsOwnDateAndStartAreNoMoveButEitherOneChangedIs() {
        Visit scheduled = visit(TODAY, VisitStatus.SCHEDULED, AINO, AINO);

        assertThat(VisitChecks.reschedule(scheduled, TODAY, NINE, TODAY)).containsExactly(UNCHANGED);
        assertThat(VisitChecks.reschedule(scheduled, TOMORROW, NINE, TODAY)).isEmpty();
        assertThat(VisitChecks.reschedule(scheduled, TODAY, ONE_PM, TODAY)).isEmpty();
    }

    // Cancelling a visit: only an open one, as the last resort

    /** "Valitettavasti peruttu" fits only a cancellation by the company, when nobody can take the visit. */
    @ParameterizedTest(name = "assigned to cleaner {0}")
    @CsvSource({"1", "2"})
    void aScheduledVisitCantBeCancelledWithItsVakiosiivoojaOrATuuraaja(long assignedCleanerId) {
        Visit scheduled = visit(TODAY, VisitStatus.SCHEDULED, assignedCleanerId, AINO);

        assertThat(VisitChecks.cancel(scheduled, TODAY)).containsExactly(NOT_OPEN);
    }

    /** Open with Aino (1), or open again after Bea (2), the tuuraaja, fell ill. */
    @ParameterizedTest(name = "assigned to cleaner {0}")
    @CsvSource({"1", "2"})
    void anOpenVisitCanBeCancelled(long assignedCleanerId) {
        Visit open = visit(TODAY, VisitStatus.NEEDS_REASSIGNMENT, assignedCleanerId, AINO);

        assertThat(VisitChecks.cancel(open, TODAY)).isEmpty();
    }

    @Test
    void aCancelledVisitCantBeMovedOrCancelledAgainAndIsntAlsoCalledNotOpen() {
        Visit cancelled = visit(TODAY, VisitStatus.CANCELLED, AINO, AINO);

        assertThat(VisitChecks.rescheduleOptions(cancelled, TODAY)).containsExactly(CANCELLED);
        assertThat(VisitChecks.reschedule(cancelled, TOMORROW, NINE, TODAY)).containsExactly(CANCELLED);
        assertThat(VisitChecks.cancel(cancelled, TODAY)).containsExactly(CANCELLED);
    }

    @Test
    void aMoveReportsSeveralViolationsInTheFixedOrder() {
        Visit cancelledYesterday = visit(YESTERDAY, VisitStatus.CANCELLED, AINO, AINO);

        assertThat(VisitChecks.reschedule(cancelledYesterday, YESTERDAY, NINE, TODAY))
                .containsExactly(PAST, CANCELLED, UNCHANGED);
    }

    /** Visit 41 at 9:00-11:00. The contract and the customer don't matter to the checks. */
    private static Visit visit(LocalDate date, VisitStatus status, long assignedCleanerId, long regularCleanerId) {
        return new Visit(41L, AggregateReference.to(7L), AggregateReference.to(8L),
                AggregateReference.to(assignedCleanerId), AggregateReference.to(regularCleanerId), date,
                LocalTime.of(9, 0), 120, status, 0);
    }

}
