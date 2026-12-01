package com.pinkkila.backend.dayboard;

import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.visit.VisitStatus;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

/**
 * Reads a {@link VisitView} from a row, for both {@link DayBoardQuery} and {@link OpenVisitsQuery}. Each query keeps
 * its whole SQL in one place and selects the visit's columns under these names: {@code visit_id}, {@code version},
 * {@code visit_date}, {@code start_time}, {@code duration_minutes}, {@code status}, {@code assigned_cleaner_id},
 * {@code assigned_cleaner_first_name}, {@code regular_cleaner_id}, {@code regular_cleaner_first_name},
 * {@code customer_first_name}, {@code customer_last_name}, {@code street_address}, {@code postal_code},
 * {@code city}, {@code key_handling}, {@code notes} and {@code pets} (an array of pet types).
 */
final class VisitRows {

    private VisitRows() {
    }

    static VisitView visit(ResultSet rs) throws SQLException {
        long assignedCleanerId = rs.getLong("assigned_cleaner_id");
        long regularCleanerId = rs.getLong("regular_cleaner_id");
        LocalTime start = rs.getObject("start_time", LocalTime.class);
        return new VisitView(
                rs.getLong("visit_id"),
                rs.getInt("version"),
                rs.getObject("visit_date", LocalDate.class),
                start,
                start.plusMinutes(rs.getInt("duration_minutes")),
                VisitStatus.valueOf(rs.getString("status")),
                assignedCleanerId != regularCleanerId,
                new VisitView.CleanerName(assignedCleanerId, rs.getString("assigned_cleaner_first_name")),
                new VisitView.CleanerName(regularCleanerId, rs.getString("regular_cleaner_first_name")),
                new VisitView.CustomerDetails(
                        rs.getString("customer_first_name"),
                        rs.getString("customer_last_name"),
                        rs.getString("street_address"),
                        rs.getString("postal_code"),
                        rs.getString("city"),
                        KeyHandling.valueOf(rs.getString("key_handling")),
                        rs.getString("notes"),
                        pets(rs.getArray("pets"))));
    }

    private static List<PetType> pets(Array array) throws SQLException {
        return Arrays.stream((String[]) array.getArray()).map(PetType::valueOf).toList();
    }

}
