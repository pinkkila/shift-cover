package com.pinkkila.backend.visit;

import com.pinkkila.backend.absence.AbsenceType;
import org.junit.jupiter.api.Test;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CustomerMessagesTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalTime HALF_PAST_EIGHT = LocalTime.of(8, 30);
    private static final LocalTime NOON = LocalTime.of(12, 0);
    private static final long VAKIOSIIVOOJA = 1;
    private static final long TUURAAJA = 2;

    @Test
    void aReassignTellsWhoTakesTheVisitAndTheDateEndsTheSentence() {
        Visit open = visit(VisitStatus.NEEDS_REASSIGNMENT, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);

        assertThat(CustomerMessages.reassigned("Liisa", open, "Bea"))
                .isEqualTo("Hei Liisa! Vakiosiivoojasi on estynyt ma 30.11. Käyntisi klo 8.30 hoitaa tuuraajana Bea.");
    }

    @Test
    void aScheduledVisitWasMovedAtTheCustomersRequest() {
        Visit scheduled = visit(VisitStatus.SCHEDULED, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);

        assertThat(CustomerMessages.moved("Liisa", scheduled, TUESDAY, NOON))
                .isEqualTo("Hei Liisa! Käyntisi on siirretty: ti 1.12. klo 12.00.");
    }

    @Test
    void aVisitWithATuuraajaIsScheduledTooSoItGetsTheSameVariant() {
        Visit withTuuraaja = visit(VisitStatus.SCHEDULED, TUURAAJA, MONDAY, HALF_PAST_EIGHT);

        assertThat(CustomerMessages.moved("Liisa", withTuuraaja, TUESDAY, NOON))
                .isEqualTo("Hei Liisa! Käyntisi on siirretty: ti 1.12. klo 12.00.");
    }

    @Test
    void anOpenVisitWasMovedBecauseTheVakiosiivoojaIsAway() {
        Visit open = visit(VisitStatus.NEEDS_REASSIGNMENT, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);

        assertThat(CustomerMessages.moved("Liisa", open, TUESDAY, NOON)).isEqualTo(
                "Hei Liisa! Vakiosiivoojasi on estynyt ma 30.11., joten siirsimme käyntisi: ti 1.12. klo 12.00. "
                        + "Pahoittelemme muutosta. Jos aika ei sovi, vastaa tähän viestiin.");
    }

    @Test
    void aCancelledVisitIsNeverMoved() {
        Visit cancelled = visit(VisitStatus.CANCELLED, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);

        assertThatIllegalArgumentException().isThrownBy(() -> CustomerMessages.moved("Liisa", cancelled, TUESDAY, NOON));
    }

    @Test
    void aCancelApologisesAndAsksTheCustomerToReplyForANewTime() {
        Visit open = visit(VisitStatus.NEEDS_REASSIGNMENT, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);

        assertThat(CustomerMessages.cancelled("Liisa", open)).isEqualTo(
                "Hei Liisa! Käyntisi ma 30.11. klo 8.30 on valitettavasti peruttu. Pahoittelemme. "
                        + "Jos haluat sopia uuden ajan, vastaa tähän viestiin.");
    }

    /** The vakiosiivooja "on estynyt", whatever the absence: a message never says why. */
    @Test
    void noMessageNamesTheAbsenceType() {
        Visit open = visit(VisitStatus.NEEDS_REASSIGNMENT, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);
        Visit scheduled = visit(VisitStatus.SCHEDULED, VAKIOSIIVOOJA, MONDAY, HALF_PAST_EIGHT);
        List<String> messages = List.of(
                CustomerMessages.reassigned("Liisa", open, "Bea"),
                CustomerMessages.moved("Liisa", scheduled, TUESDAY, NOON),
                CustomerMessages.moved("Liisa", open, TUESDAY, NOON),
                CustomerMessages.cancelled("Liisa", open));
        // The names in the code and the labels in the absence dialog.
        String[] absenceTypes = Stream.concat(
                        Arrays.stream(AbsenceType.values()).map(Enum::name),
                        Stream.of("Sairauspoissaolo", "Tilapäinen hoitovapaa", "Loma", "Muu poissaolo"))
                .toArray(String[]::new);

        assertThat(messages).allSatisfy(message -> assertThat(message).doesNotContainIgnoringCase(absenceTypes));
    }

    /** Only the status, the date and the start time matter to the messages. */
    private static Visit visit(VisitStatus status, long assignedCleanerId, LocalDate date, LocalTime start) {
        return new Visit(1L, AggregateReference.to(1L), AggregateReference.to(1L),
                AggregateReference.to(assignedCleanerId), AggregateReference.to(VAKIOSIIVOOJA), date, start, 90,
                status, 0);
    }

}
