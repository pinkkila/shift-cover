package com.pinkkila.backend.dayboard;

import com.pinkkila.backend.TestcontainersConfiguration;
import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.dayboard.VisitView.CleanerName;
import com.pinkkila.backend.dayboard.VisitView.CustomerDetails;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import com.pinkkila.backend.visit.VisitStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static com.pinkkila.backend.TestData.cleanerNamed;
import static com.pinkkila.backend.TestData.contract;
import static com.pinkkila.backend.TestData.customerNamed;
import static com.pinkkila.backend.TestData.visit;
import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@Import({TestcontainersConfiguration.class, OpenVisitsQuery.class})
class OpenVisitsQueryTests {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDate WEDNESDAY = MONDAY.plusDays(2);

    @Autowired
    private OpenVisitsQuery openVisitsQuery;
    @Autowired
    private CleanerRepository cleaners;
    @Autowired
    private CustomerRepository customers;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private VisitRepository visits;

    /** Today is Tuesday. Aino is the regular cleaner of every visit; Bea took one and then fell ill too. */
    @Test
    void everyOpenVisitFromTodayOnByDateAndStartTime() {
        Cleaner aino = cleaners.save(cleanerNamed("Aino"));
        Cleaner bea = cleaners.save(cleanerNamed("Bea"));
        Customer liisa = customers.save(customerNamed("Liisa", "Virtanen", PetType.DOG));
        Contract contract = contracts.save(contract(liisa, aino));

        // Saved out of order, so the result's order comes from the query.
        Visit wednesday = visits.save(open(visit(contract, aino, WEDNESDAY, LocalTime.of(8, 0), 60)));
        Visit tuesdayAfternoon = visits.save(open(visit(contract, aino, TUESDAY, LocalTime.of(13, 0), 60)));
        Visit tuesdayMorning = visits.save(open(visit(contract, bea, TUESDAY, LocalTime.of(9, 0), 60)));
        // Left out: yesterday's open visit, and today's scheduled and cancelled ones.
        visits.save(open(visit(contract, aino, MONDAY, LocalTime.of(9, 0), 60)));
        visits.save(visit(contract, aino, TUESDAY, LocalTime.of(11, 0), 60));
        visits.save(visit(contract, aino, TUESDAY, LocalTime.of(15, 0), 60).withStatus(VisitStatus.CANCELLED));

        List<VisitView> openVisits = openVisitsQuery.from(TUESDAY);

        assertThat(openVisits).extracting(VisitView::id)
                .containsExactly(tuesdayMorning.id(), tuesdayAfternoon.id(), wednesday.id());
        assertThat(openVisits.getFirst()).isEqualTo(new VisitView(tuesdayMorning.id(), 0, TUESDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), VisitStatus.NEEDS_REASSIGNMENT, true,
                new CleanerName(bea.id(), "Bea"), new CleanerName(aino.id(), "Aino"),
                new CustomerDetails("Liisa", "Virtanen", "Kuvitteellinen tie 1", "00100", "Helsinki",
                        KeyHandling.KEY_BOX, "", List.of(PetType.DOG))));
    }

    @Test
    void withoutOpenVisitsTheListIsEmpty() {
        assertThat(openVisitsQuery.from(TUESDAY)).isEmpty();
    }

    private static Visit open(Visit visit) {
        return visit.withStatus(VisitStatus.NEEDS_REASSIGNMENT);
    }

}
