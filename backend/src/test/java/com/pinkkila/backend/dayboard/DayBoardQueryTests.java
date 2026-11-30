package com.pinkkila.backend.dayboard;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.absence.AbsenceRepository;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.dayboard.DayBoard.BoardCleaner;
import com.pinkkila.backend.dayboard.DayBoard.BoardCustomer;
import com.pinkkila.backend.dayboard.DayBoard.BoardVisit;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import com.pinkkila.backend.visit.VisitStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import java.time.LocalTime;
import java.util.List;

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
        Customer liisa = customers.save(customerNamed("Liisa", "Virtanen", PetType.DOG, PetType.CAT));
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

        DayBoard board = dayBoardQuery.forDate(MONDAY);

        assertThat(board).isEqualTo(new DayBoard(MONDAY, List.of(
                new BoardCleaner(aino.id(), "Aino", true, List.of(
                        new BoardVisit(open.id(), LocalTime.of(8, 0), LocalTime.of(10, 0),
                                VisitStatus.NEEDS_REASSIGNMENT, false,
                                new BoardCustomer("Liisa", "Virtanen", List.of(PetType.CAT, PetType.DOG))),
                        new BoardVisit(cancelled.id(), LocalTime.of(12, 0), LocalTime.of(13, 0),
                                VisitStatus.CANCELLED, false, new BoardCustomer("Matti", "Mäki", List.of())))),
                new BoardCleaner(bea.id(), "Bea", false, List.of(
                        new BoardVisit(bySubstitute.id(), LocalTime.of(10, 0), LocalTime.of(12, 0),
                                VisitStatus.SCHEDULED, true, new BoardCustomer("Matti", "Mäki", List.of())))),
                new BoardCleaner(cecilia.id(), "Cecilia", false, List.of()))));
    }

}
