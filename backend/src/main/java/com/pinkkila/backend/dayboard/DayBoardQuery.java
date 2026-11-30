package com.pinkkila.backend.dayboard;

import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.visit.VisitStatus;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The day board in one SQL query: every cleaner left-joined to their absence and their visits on the date, with
 * the customers. No N+1 queries, and the SQL is easy to review.
 */
@Repository
public class DayBoardQuery {

    // The absence join can't duplicate rows: the exclusion constraint allows at most one absence per cleaner and
    // day. Cancelled visits are included, so the board matches the change log.
    private static final String SQL = """
            SELECT c.id AS cleaner_id, c.first_name AS cleaner_first_name, (a.id IS NOT NULL) AS absent,
                   v.id AS visit_id, v.start_time, v.duration_minutes, v.status,
                   (v.assigned_cleaner_id <> v.regular_cleaner_id) AS substitute,
                   cu.first_name AS customer_first_name, cu.last_name AS customer_last_name,
                   ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
            FROM cleaner c
            LEFT JOIN absence a ON a.cleaner_id = c.id AND :date BETWEEN a.start_date AND a.end_date
            LEFT JOIN visit v ON v.assigned_cleaner_id = c.id AND v.visit_date = :date
            LEFT JOIN customer cu ON cu.id = v.customer_id
            ORDER BY c.first_name, c.id, v.start_time
            """;

    /** One row of the query: a cleaner, and one of their visits or none. */
    record DayBoardRow(
            long cleanerId,
            String cleanerFirstName,
            boolean absent,
            @Nullable Long visitId,
            @Nullable LocalTime startTime,
            @Nullable Integer durationMinutes,
            @Nullable String status,
            @Nullable Boolean substitute,
            @Nullable String customerFirstName,
            @Nullable String customerLastName,
            List<String> pets) {
    }

    private final JdbcClient jdbcClient;

    public DayBoardQuery(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public DayBoard forDate(LocalDate date) {
        List<DayBoardRow> rows = jdbcClient.sql(SQL).param("date", date).query(DayBoardQuery::row).list();
        return new DayBoard(date, group(rows));
    }

    /** One cleaner per id, in the query's order, each with their visits in time order. */
    private static List<DayBoard.BoardCleaner> group(List<DayBoardRow> rows) {
        Map<Long, List<DayBoardRow>> byCleaner = new LinkedHashMap<>();
        rows.forEach(row -> byCleaner.computeIfAbsent(row.cleanerId(), id -> new ArrayList<>()).add(row));
        return byCleaner.values().stream().map(cleanerRows -> {
            DayBoardRow first = cleanerRows.getFirst();
            List<DayBoard.BoardVisit> visits = cleanerRows.stream()
                    .filter(row -> row.visitId() != null)
                    .map(DayBoardQuery::visit)
                    .toList();
            return new DayBoard.BoardCleaner(first.cleanerId(), first.cleanerFirstName(), first.absent(), visits);
        }).toList();
    }

    private static DayBoard.BoardVisit visit(DayBoardRow row) {
        LocalTime start = row.startTime();
        return new DayBoard.BoardVisit(row.visitId(), start, start.plusMinutes(row.durationMinutes()),
                VisitStatus.valueOf(row.status()), Boolean.TRUE.equals(row.substitute()),
                new DayBoard.BoardCustomer(row.customerFirstName(), row.customerLastName(),
                        row.pets().stream().map(PetType::valueOf).toList()));
    }

    private static DayBoardRow row(ResultSet rs, int rowNum) throws SQLException {
        return new DayBoardRow(
                rs.getLong("cleaner_id"),
                rs.getString("cleaner_first_name"),
                rs.getBoolean("absent"),
                rs.getObject("visit_id", Long.class),
                rs.getObject("start_time", LocalTime.class),
                rs.getObject("duration_minutes", Integer.class),
                rs.getString("status"),
                rs.getObject("substitute", Boolean.class),
                rs.getString("customer_first_name"),
                rs.getString("customer_last_name"),
                strings(rs.getArray("pets")));
    }

    private static List<String> strings(Array array) throws SQLException {
        return Arrays.asList((String[]) array.getArray());
    }

}
