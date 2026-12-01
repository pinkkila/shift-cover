package com.pinkkila.backend.dayboard;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The day board in one SQL query: every cleaner left-joined to their absence and their visits on the date, with
 * the customers and the visits' regular cleaners. No N+1 queries, and the SQL is easy to review.
 */
@Repository
public class DayBoardQuery {

    // The absence join can't duplicate rows: the exclusion constraint allows at most one absence per cleaner and
    // day. Cancelled visits are included, so the board matches the change log. The visit's columns are named as
    // VisitRows reads them; the row's cleaner is the visit's assigned cleaner.
    private static final String SQL = """
            SELECT c.id AS cleaner_id, c.first_name AS cleaner_first_name, (a.id IS NOT NULL) AS absent,
                   v.id AS visit_id, v.version, v.visit_date, v.start_time, v.duration_minutes, v.status,
                   v.assigned_cleaner_id, c.first_name AS assigned_cleaner_first_name,
                   v.regular_cleaner_id, rc.first_name AS regular_cleaner_first_name,
                   cu.first_name AS customer_first_name, cu.last_name AS customer_last_name,
                   cu.street_address, cu.postal_code, cu.city, cu.key_handling, cu.notes,
                   ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
            FROM cleaner c
            LEFT JOIN absence a ON a.cleaner_id = c.id AND :date BETWEEN a.start_date AND a.end_date
            LEFT JOIN visit v ON v.assigned_cleaner_id = c.id AND v.visit_date = :date
            LEFT JOIN customer cu ON cu.id = v.customer_id
            LEFT JOIN cleaner rc ON rc.id = v.regular_cleaner_id
            ORDER BY c.first_name, c.id, v.start_time
            """;

    /** One row of the query: a cleaner, and one of their visits or none. */
    record DayBoardRow(long cleanerId, String cleanerFirstName, boolean absent, @Nullable VisitView visit) {
    }

    private final JdbcClient jdbcClient;

    public DayBoardQuery(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** @param today from the injected Clock, so the board can say whether the date is past */
    public DayBoard forDate(LocalDate date, LocalDate today) {
        List<DayBoardRow> rows = jdbcClient.sql(SQL).param("date", date).query(DayBoardQuery::row).list();
        return new DayBoard(date, date.isBefore(today), group(rows));
    }

    /** One cleaner per id, in the query's order, each with their visits in time order. */
    private static List<DayBoard.BoardCleaner> group(List<DayBoardRow> rows) {
        Map<Long, List<DayBoardRow>> byCleaner = new LinkedHashMap<>();
        rows.forEach(row -> byCleaner.computeIfAbsent(row.cleanerId(), id -> new ArrayList<>()).add(row));
        return byCleaner.values().stream().map(cleanerRows -> {
            DayBoardRow first = cleanerRows.getFirst();
            List<VisitView> visits = cleanerRows.stream().map(DayBoardRow::visit).filter(Objects::nonNull).toList();
            return new DayBoard.BoardCleaner(first.cleanerId(), first.cleanerFirstName(), first.absent(), visits);
        }).toList();
    }

    private static DayBoardRow row(ResultSet rs, int rowNum) throws SQLException {
        return new DayBoardRow(
                rs.getLong("cleaner_id"),
                rs.getString("cleaner_first_name"),
                rs.getBoolean("absent"),
                // A cleaner without visits that day has one row, with nulls for the visit.
                rs.getObject("visit_id") == null ? null : VisitRows.visit(rs));
    }

}
