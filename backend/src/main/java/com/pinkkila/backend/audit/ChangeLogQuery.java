package com.pinkkila.backend.audit;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/** Muutosloki in one SQL query: the newest change events, each with the day its "Näytä päivä" link opens. */
@Repository
public class ChangeLogQuery {

    /** The demo is reset every night, so a day's log rarely reaches this. */
    static final int NEWEST = 100;

    // Every event refers to a visit or an absence (ck_change_event_target), so the board date is never null. The
    // visit's date is where the visit is now, so after a later move the link opens its new day. The id breaks ties
    // between events saved at the same moment, so the order is always the same.
    private static final String SQL = """
            SELECT e.id, e.created_at, e.summary, COALESCE(v.visit_date, a.start_date) AS board_date
            FROM change_event e
            LEFT JOIN visit v ON v.id = e.visit_id
            LEFT JOIN absence a ON a.id = e.absence_id
            ORDER BY e.created_at DESC, e.id DESC
            LIMIT :limit
            """;

    private final JdbcClient jdbcClient;

    public ChangeLogQuery(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** @param zone the Clock's zone: the times are shown as wall-clock values there */
    public List<ChangeLog.Entry> newest(ZoneId zone) {
        return jdbcClient.sql(SQL).param("limit", NEWEST)
                .query((rs, rowNum) -> {
                    ZonedDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class)
                            .atZoneSameInstant(zone);
                    return new ChangeLog.Entry(rs.getLong("id"), createdAt.toLocalDate(), createdAt.toLocalTime(),
                            rs.getString("summary"), rs.getObject("board_date", LocalDate.class));
                })
                .list();
    }

}
