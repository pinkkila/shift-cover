package com.pinkkila.backend.dayboard;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/** The visits that need a tuuraaja, a new time or a cancellation, in one SQL query. */
@Repository
public class OpenVisitsQuery {

    // The visit's columns are named as VisitRows reads them. The id breaks ties between two cleaners' visits that
    // start at the same time, so the order is always the same.
    private static final String SQL = """
            SELECT v.id AS visit_id, v.version, v.visit_date, v.start_time, v.duration_minutes, v.status,
                   v.assigned_cleaner_id, ac.first_name AS assigned_cleaner_first_name,
                   v.regular_cleaner_id, rc.first_name AS regular_cleaner_first_name,
                   cu.first_name AS customer_first_name, cu.last_name AS customer_last_name,
                   cu.street_address, cu.postal_code, cu.city, cu.key_handling, cu.notes,
                   ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
            FROM visit v
            JOIN cleaner ac ON ac.id = v.assigned_cleaner_id
            JOIN cleaner rc ON rc.id = v.regular_cleaner_id
            JOIN customer cu ON cu.id = v.customer_id
            WHERE v.status = 'NEEDS_REASSIGNMENT' AND v.visit_date >= :today
            ORDER BY v.visit_date, v.start_time, v.id
            """;

    private final JdbcClient jdbcClient;

    public OpenVisitsQuery(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * Every open visit from {@code today} on, by date and start time: the most urgent first. Today's visits count
     * whatever the time of day, like everywhere else in the demo.
     */
    public List<VisitView> from(LocalDate today) {
        return jdbcClient.sql(SQL).param("today", today).query((rs, rowNum) -> VisitRows.visit(rs)).list();
    }

}
