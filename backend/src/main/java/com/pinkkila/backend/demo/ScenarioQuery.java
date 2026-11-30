package com.pinkkila.backend.demo;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDate;

/** The current scenario: today's scenario date and the scenario cleaner's ID, which changes with every reset. */
@Repository
class ScenarioQuery {

    private final JdbcClient jdbcClient;
    private final Clock clock;

    ScenarioQuery(JdbcClient jdbcClient, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.clock = clock;
    }

    DemoScenario current() {
        // The demo cleaners' first names are unique (DemoTablesTests checks it), and a reset never leaves the table
        // half-written.
        String firstName = DemoTables.CLEANERS.get(ScenarioDay.AINO).firstName();
        long cleanerId = jdbcClient.sql("SELECT id FROM cleaner WHERE first_name = :firstName")
                .param("firstName", firstName)
                .query(Long.class)
                .single();
        return new DemoScenario(cleanerId, firstName, DemoCalendar.scenarioDate(LocalDate.now(clock)));
    }

}
