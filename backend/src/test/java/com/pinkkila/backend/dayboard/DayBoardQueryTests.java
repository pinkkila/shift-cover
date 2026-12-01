package com.pinkkila.backend.dayboard;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.absence.AbsenceRepository;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerPet;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.dayboard.DayBoard.BoardCleaner;
import com.pinkkila.backend.dayboard.VisitView.CleanerName;
import com.pinkkila.backend.dayboard.VisitView.CustomerDetails;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import com.pinkkila.backend.visit.VisitStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static com.pinkkila.backend.TestData.MONDAY;
import static com.pinkkila.backend.TestData.absence;
import static com.pinkkila.backend.TestData.cleanerNamed;
import static com.pinkkila.backend.TestData.contract;
import static com.pinkkila.backend.TestData.customerNamed;
import static com.pinkkila.backend.TestData.visit;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import({TestcontainersConfiguration.class, DayBoardQuery.class})
class DayBoardQueryTests {

    @Autowired
    private DayBoardQuery dayBoardQuery;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private VisitRepository visits;
    @Autowired
    private AbsenceRepository absences;

    @Test
    void theBoardHasEveryCleanerInNameOrderWithTheirVisitsOnThatDateOnly() {
        // Saved out of name order, so the result's order comes from the query.
        Cleaner bea = cleaners.save(cleanerNamed("Bea"));
        Cleaner aino = cleaners.save(cleanerNamed("Aino"));
        Cleaner cecilia = cleaners.save(cleanerNamed("Cecilia"));
        // Liisa's details all differ from TestData's defaults, so a column read from the wrong place shows.
        Customer liisa = customers.save(new Customer(null, "Liisa", "Virtanen", "Esimerkkikuja 4", "00560",
                "Helsinki", "040 000 0001", 60.206, 24.975, KeyHandling.AT_OFFICE, "Imuri eteisen kaapissa.",
                Set.of(new CustomerPet(PetType.DOG), new CustomerPet(PetType.CAT))));
        Customer matti = customers.save(customerNamed("Matti", "Mäki"));
        Contract liisasContract = contracts.save(contract(liisa, aino));
        Contract mattisContract = contracts.save(contract(matti, aino));

        // Aino is absent: her visits stay on her row. Saved out of time order.
        absences.save(absence(aino, MONDAY, MONDAY.plusDays(1)));
        Visit cancelled = visits.save(visit(mattisContract, aino, MONDAY, LocalTime.of(12, 0), 60)
                .withStatus(VisitStatus.CANCELLED));
        Visit open = visits.save(visit(liisasContract, aino, MONDAY, LocalTime.of(8, 0), 120)
                .withStatus(VisitStatus.NEEDS_REASSIGNMENT));
        // Bea stands in for Aino at Matti's; her visit on Tuesday isn't on Monday's board.
        Visit bySubstitute = visits.save(visit(mattisContract, bea, MONDAY, LocalTime.of(10, 0), 120));
        visits.save(visit(mattisContract, bea, MONDAY.plusDays(1), LocalTime.of(10, 0), 60));
        // Cecilia's absence ended the day before, and she has no visits.
        absences.save(absence(cecilia, MONDAY.minusDays(7), MONDAY.minusDays(1)));

        DayBoard board = dayBoardQuery.forDate(MONDAY, MONDAY);

        CustomerDetails liisasDetails = new CustomerDetails("Liisa", "Virtanen", "Esimerkkikuja 4", "00560",
                "Helsinki", KeyHandling.AT_OFFICE, "Imuri eteisen kaapissa.", List.of(PetType.CAT, PetType.DOG));
        CustomerDetails mattisDetails = new CustomerDetails("Matti", "Mäki", "Kuvitteellinen tie 1", "00100",
                "Helsinki", KeyHandling.KEY_BOX, "", List.of());
        assertThat(board).isEqualTo(new DayBoard(MONDAY, false, List.of(
                new BoardCleaner(aino.id(), "Aino", true, List.of(
                        new VisitView(open.id(), 0, MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0),
                                VisitStatus.NEEDS_REASSIGNMENT, false, name(aino), name(aino), liisasDetails),
                        new VisitView(cancelled.id(), 0, MONDAY, LocalTime.of(12, 0), LocalTime.of(13, 0),
                                VisitStatus.CANCELLED, false, name(aino), name(aino), mattisDetails))),
                new BoardCleaner(bea.id(), "Bea", false, List.of(
                        new VisitView(bySubstitute.id(), 0, MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0),
                                VisitStatus.SCHEDULED, true, name(bea), name(aino), mattisDetails))),
                new BoardCleaner(cecilia.id(), "Cecilia", false, List.of()))));
    }

    @Test
    void aDateBeforeTodayIsPastButTodayIsNot() {
        assertThat(dayBoardQuery.forDate(MONDAY.minusDays(1), MONDAY).past()).isTrue();
        assertThat(dayBoardQuery.forDate(MONDAY, MONDAY).past()).isFalse();
        assertThat(dayBoardQuery.forDate(MONDAY.plusDays(1), MONDAY).past()).isFalse();
    }

    private static CleanerName name(Cleaner cleaner) {
        return new CleanerName(cleaner.id(), cleaner.firstName());
    }

}
