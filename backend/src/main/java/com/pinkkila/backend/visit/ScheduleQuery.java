package com.pinkkila.backend.visit;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.scheduling.AbsencePeriod;
import com.pinkkila.backend.scheduling.Candidate;
import com.pinkkila.backend.scheduling.CleanerProfile;
import com.pinkkila.backend.scheduling.CleanerSummary;
import com.pinkkila.backend.scheduling.DayContext;
import com.pinkkila.backend.scheduling.DayVisit;
import com.pinkkila.backend.scheduling.GeoPoint;
import com.pinkkila.backend.scheduling.PlannedVisit;
import com.pinkkila.backend.scheduling.VisitToFill;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Loads the input of the ranker and the rules for one visit, always with the same five queries, however many
 * cleaners and visits there are: the customer, the cleaners, the day's visits, the day's absences and the past
 * visits at the customer. The repositories would load each cleaner's restrictions with a query of its own.
 */
@Repository
class ScheduleQuery {

    private static final String CUSTOMER = """
            SELECT cu.lat, cu.lon,
                   ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
            FROM customer cu
            WHERE cu.id = :customerId
            """;

    private static final String CLEANERS = """
            SELECT c.id, c.first_name, c.home_lat, c.home_lon, c.work_start, c.work_end, c.max_minutes_per_day,
                   ARRAY(SELECT r.type FROM cleaner_restriction r WHERE r.cleaner_id = c.id ORDER BY r.type)
                       AS restrictions
            FROM cleaner c
            ORDER BY c.first_name, c.id
            """;

    // Open visits count too: they still hold their absent cleaner's time.
    private static final String DAY_VISITS = """
            SELECT v.id, v.assigned_cleaner_id, v.start_time, v.duration_minutes, cu.lat, cu.lon,
                   ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
            FROM visit v
            JOIN customer cu ON cu.id = v.customer_id
            WHERE v.visit_date = :date AND v.status <> 'CANCELLED'
            """;

    private static final String DAY_ABSENCES = """
            SELECT cleaner_id, start_date, end_date
            FROM absence
            WHERE :date BETWEEN start_date AND end_date
            """;

    // Done visits only: before today, and not cancelled.
    private static final String PAST_VISITS_AT_CUSTOMER = """
            SELECT assigned_cleaner_id, count(*) AS visits
            FROM visit
            WHERE customer_id = :customerId AND visit_date < :today AND status <> 'CANCELLED'
            GROUP BY assigned_cleaner_id
            """;

    /** One of the day's visits, before it is grouped by cleaner. */
    private record CleanersVisit(long cleanerId, DayVisit visit) {
    }

    private record CleanersAbsence(long cleanerId, AbsencePeriod absence) {
    }

    private final JdbcClient jdbcClient;

    ScheduleQuery(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** @param today from the injected Clock: the history counts the visits before it */
    ScheduleInput forVisit(Visit visit, LocalDate today) {
        long customerId = visit.customerId().getId();
        LocalDate date = visit.visitDate();
        PlannedVisit planned = jdbcClient.sql(CUSTOMER).param("customerId", customerId)
                .query((rs, rowNum) -> new PlannedVisit(date, visit.startTime(), visit.durationMinutes(),
                        location(rs), enums(rs.getArray("pets"), PetType.class)))
                .single();
        VisitToFill toFill = new VisitToFill(visit.id(), visit.assignedCleanerId().getId(),
                visit.regularCleanerId().getId(), planned);

        List<Candidate> cleaners = jdbcClient.sql(CLEANERS).query(ScheduleQuery::candidate).list();
        Map<Long, List<DayVisit>> visitsByCleaner = jdbcClient.sql(DAY_VISITS).param("date", date)
                .query((rs, rowNum) -> new CleanersVisit(rs.getLong("assigned_cleaner_id"), new DayVisit(
                        rs.getLong("id"), new PlannedVisit(date, rs.getObject("start_time", LocalTime.class),
                        rs.getInt("duration_minutes"), location(rs), enums(rs.getArray("pets"), PetType.class)))))
                .list().stream()
                .collect(Collectors.groupingBy(CleanersVisit::cleanerId,
                        Collectors.mapping(CleanersVisit::visit, Collectors.toList())));
        Map<Long, List<AbsencePeriod>> absencesByCleaner = jdbcClient.sql(DAY_ABSENCES).param("date", date)
                .query((rs, rowNum) -> new CleanersAbsence(rs.getLong("cleaner_id"), new AbsencePeriod(
                        rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class))))
                .list().stream()
                .collect(Collectors.groupingBy(CleanersAbsence::cleanerId,
                        Collectors.mapping(CleanersAbsence::absence, Collectors.toList())));
        Map<Long, Integer> pastVisits = jdbcClient.sql(PAST_VISITS_AT_CUSTOMER)
                .param("customerId", customerId).param("today", today)
                .query((rs, rowNum) -> Map.entry(rs.getLong("assigned_cleaner_id"), rs.getInt("visits")))
                .list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        return new ScheduleInput(toFill, cleaners, new DayContext(visitsByCleaner, absencesByCleaner, pastVisits));
    }

    private static Candidate candidate(ResultSet rs, int rowNum) throws SQLException {
        return new Candidate(
                new CleanerSummary(rs.getLong("id"), rs.getString("first_name")),
                new CleanerProfile(
                        new GeoPoint(rs.getDouble("home_lat"), rs.getDouble("home_lon")),
                        rs.getObject("work_start", LocalTime.class),
                        rs.getObject("work_end", LocalTime.class),
                        rs.getInt("max_minutes_per_day"),
                        enums(rs.getArray("restrictions"), RestrictionType.class)));
    }

    private static GeoPoint location(ResultSet rs) throws SQLException {
        return new GeoPoint(rs.getDouble("lat"), rs.getDouble("lon"));
    }

    private static <E extends Enum<E>> Set<E> enums(Array array, Class<E> type) throws SQLException {
        return Arrays.stream((String[]) array.getArray())
                .map(name -> Enum.valueOf(type, name))
                .collect(Collectors.toUnmodifiableSet());
    }

}
