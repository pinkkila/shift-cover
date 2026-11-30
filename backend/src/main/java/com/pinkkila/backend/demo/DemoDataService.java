package com.pinkkila.backend.demo;

import com.pinkkila.backend.cleaner.Cleaner;
import com.pinkkila.backend.cleaner.CleanerRepository;
import com.pinkkila.backend.cleaner.CleanerRestriction;
import com.pinkkila.backend.customer.Contract;
import com.pinkkila.backend.customer.ContractRepository;
import com.pinkkila.backend.customer.Customer;
import com.pinkkila.backend.customer.CustomerPet;
import com.pinkkila.backend.customer.CustomerRepository;
import com.pinkkila.backend.visit.Visit;
import com.pinkkila.backend.visit.VisitRepository;
import com.pinkkila.backend.visit.VisitStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/** Replaces all data with a freshly generated demo for today. */
@Service
class DemoDataService {

    private static final Logger log = LoggerFactory.getLogger(DemoDataService.class);

    private final JdbcClient jdbcClient;
    private final CleanerRepository cleaners;
    private final CustomerRepository customers;
    private final ContractRepository contracts;
    private final VisitRepository visits;
    private final Clock clock;

    DemoDataService(JdbcClient jdbcClient, CleanerRepository cleaners, CustomerRepository customers,
                    ContractRepository contracts, VisitRepository visits, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.cleaners = cleaners;
        this.customers = customers;
        this.contracts = contracts;
        this.visits = visits;
        this.clock = clock;
    }

    /**
     * Empties every table and writes the plan for today, in one transaction. TRUNCATE locks the tables, so a request
     * that arrives meanwhile waits and then sees the old data or the new, never half of either.
     *
     * <p>Without RESTART IDENTITY: the IDs keep counting, so a stale browser tab that sends "reassign visit 41" gets a
     * 404 instead of changing a new, different visit 41.
     *
     * @param trigger why the reset ran (startup, nightly or manual), for the log
     */
    @Transactional
    public void reset(String trigger) {
        DemoData data = DemoDataPlanner.plan(LocalDate.now(clock));
        jdbcClient.sql("TRUNCATE change_event, absence, visit, contract, customer_pet, customer, cleaner_restriction, "
                + "cleaner").update();
        write(data);
        log.info("demo.reset trigger={} cleaners={} customers={} visits={}", trigger, data.cleaners().size(),
                data.customers().size(), data.visits().size());
    }

    /**
     * Cleaners, customers, contracts, visits. saveAll returns the saved aggregates in the order given, and a local
     * key is the position in the plan's list, so each ID list maps local keys to the IDs the database assigned.
     */
    private void write(DemoData data) {
        List<Long> cleanerIds = cleaners.saveAll(data.cleaners().stream().map(DemoDataService::cleaner).toList())
                .stream().map(Cleaner::id).toList();
        List<Long> customerIds = customers.saveAll(data.customers().stream().map(DemoDataService::customer).toList())
                .stream().map(Customer::id).toList();
        List<Long> contractIds = contracts.saveAll(data.contracts().stream()
                        .map(contract -> contract(contract, customerIds, cleanerIds)).toList())
                .stream().map(Contract::id).toList();
        visits.saveAll(data.visits().stream()
                .map(visit -> visit(visit, contractIds, customerIds, cleanerIds)).toList());
    }

    private static Cleaner cleaner(DemoCleaner cleaner) {
        return new Cleaner(null, cleaner.firstName(), cleaner.lastName(), cleaner.homeArea().centre().lat(),
                cleaner.homeArea().centre().lon(), cleaner.workStart(), cleaner.workEnd(),
                cleaner.maxMinutesPerDay(),
                cleaner.restrictions().stream().map(CleanerRestriction::new).collect(Collectors.toSet()));
    }

    private static Customer customer(DemoCustomer customer) {
        return new Customer(null, customer.firstName(), customer.lastName(), customer.streetAddress(),
                customer.postalArea().code(), customer.postalArea().city(), customer.phone(),
                customer.location().lat(), customer.location().lon(), customer.keyHandling(), customer.notes(),
                customer.pets().stream().map(CustomerPet::new).collect(Collectors.toSet()));
    }

    private static Contract contract(DemoContract contract, List<Long> customerIds, List<Long> cleanerIds) {
        return new Contract(null, AggregateReference.to(customerIds.get(contract.customerKey())),
                AggregateReference.to(cleanerIds.get(contract.cleanerKey())), contract.frequency(),
                contract.firstVisitDate(), contract.startTime(), contract.durationMinutes());
    }

    private static Visit visit(DemoVisit visit, List<Long> contractIds, List<Long> customerIds,
                               List<Long> cleanerIds) {
        return new Visit(null, AggregateReference.to(contractIds.get(visit.contractKey())),
                AggregateReference.to(customerIds.get(visit.customerKey())),
                AggregateReference.to(cleanerIds.get(visit.assignedCleanerKey())),
                AggregateReference.to(cleanerIds.get(visit.regularCleanerKey())), visit.date(), visit.startTime(),
                visit.durationMinutes(), VisitStatus.SCHEDULED, null);
    }

}
