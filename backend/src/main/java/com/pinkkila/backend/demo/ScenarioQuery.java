package com.pinkkila.backend.demo;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDate;

/**
 * The current scenario: today's scenario date, the scenario cleaner's ID, which changes with every reset, and the
 * state behind the "Kokeile näin" hint, in one SQL query.
 */
@Repository
class ScenarioQuery {

    // Open visits go by the vakiosiivooja (regular_cleaner_id), not by who has them now (see ScenarioState).
    private static final String SQL = """
            SELECT c.id,
                   EXISTS (SELECT 1 FROM absence a
                           WHERE a.cleaner_id = c.id AND :date BETWEEN a.start_date AND a.end_date) AS absent,
                   EXISTS (SELECT 1 FROM visit v
                           WHERE v.regular_cleaner_id = c.id AND v.status = 'NEEDS_REASSIGNMENT'
                             AND v.visit_date >= :date) AS open_visits_left
            FROM cleaner c
            WHERE c.first_name = :firstName
            """;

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
        LocalDate date = DemoCalendar.scenarioDate(LocalDate.now(clock));
        return jdbcClient.sql(SQL)
                .param("firstName", firstName)
                .param("date", date)
                .query((rs, rowNum) -> new DemoScenario(rs.getLong("id"), firstName, date,
                        ScenarioState.of(rs.getBoolean("absent"), rs.getBoolean("open_visits_left"))))
                .single();
    }

}
