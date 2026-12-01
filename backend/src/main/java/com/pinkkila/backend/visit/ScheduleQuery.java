package com.pinkkila.backend.visit;

import com.pinkkila.backend.cleaner.RestrictionType;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.scheduling.AbsencePeriod;
import com.pinkkila.backend.scheduling.Candidate;
import com.pinkkila.backend.scheduling.CleanerCalendar;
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
 * Loads the input of the ranker, the slot finder and the rules for one visit, always with the same number of queries
 * however many cleaners, visits and days there are. The repositories would load each cleaner's restrictions with a
 * query of its own.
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

    private static final String CLEANER = """
            SELECT c.id, c.first_name, c.home_lat, c.home_lon, c.work_start, c.work_end, c.max_minutes_per_day,
                   ARRAY(SELECT r.type FROM cleaner_restriction r WHERE r.cleaner_id = c.id ORDER BY r.type)
                       AS restrictions
            FROM cleaner c
            WHERE c.id = :cleanerId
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

    // One cleaner's days. Open visits count here too, as on the ranker's day.
    private static final String CLEANER_VISITS = """
            SELECT v.id, v.visit_date, v.start_time, v.duration_minutes, cu.lat, cu.lon,
                   ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
            FROM visit v
            JOIN customer cu ON cu.id = v.customer_id
            WHERE v.assigned_cleaner_id = :cleanerId AND v.visit_date BETWEEN :from AND :to
              AND v.status <> 'CANCELLED'
            """;

    // Every absence that covers at least one of the days.
    private static final String CLEANER_ABSENCES = """
            SELECT start_date, end_date
            FROM absence
            WHERE cleaner_id = :cleanerId AND start_date <= :to AND end_date >= :from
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

    /**
     * The input of the ranker and of reassign's rules check, with five queries: the customer, the cleaners, the
     * day's visits, the day's absences and the past visits at the customer.
     *
     * @param today from the injected Clock: the history counts the visits before it
     */
    ScheduleInput forVisit(Visit visit, LocalDate today) {
        long customerId = visit.customerId().getId();
        LocalDate date = visit.visitDate();
        VisitToFill toFill = new VisitToFill(visit.id(), visit.assignedCleanerId().getId(),
                visit.regularCleanerId().getId(), planned(visit));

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

    /**
     * The input of the slot finder and of a move's rules check, for the visit's vakiosiivooja, who has the visit
     * after a move. Four queries, however many days: the customer, the vakiosiivooja, and their visits and absences
     * from {@code from} to {@code to}, both inclusive.
     */
    MoveInput forMove(Visit visit, LocalDate from, LocalDate to) {
        long cleanerId = visit.regularCleanerId().getId();
        DayVisit moved = new DayVisit(visit.id(), planned(visit));
        Candidate regularCleaner = jdbcClient.sql(CLEANER).param("cleanerId", cleanerId)
                .query(ScheduleQuery::candidate)
                .single();
        Map<LocalDate, List<DayVisit>> visitsByDate = jdbcClient.sql(CLEANER_VISITS)
                .param("cleanerId", cleanerId).param("from", from).param("to", to)
                .query((rs, rowNum) -> new DayVisit(rs.getLong("id"), new PlannedVisit(
                        rs.getObject("visit_date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                        rs.getInt("duration_minutes"), location(rs), enums(rs.getArray("pets"), PetType.class))))
                .list().stream()
                .collect(Collectors.groupingBy(dayVisit -> dayVisit.planned().date()));
        List<AbsencePeriod> absences = jdbcClient.sql(CLEANER_ABSENCES)
                .param("cleanerId", cleanerId).param("from", from).param("to", to)
                .query((rs, rowNum) -> new AbsencePeriod(
                        rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class)))
                .list();
        return new MoveInput(moved, regularCleaner, new CleanerCalendar(visitsByDate, absences));
    }

    /** The visit as the rules see it, at its current date and time, with its customer's location and pets. */
    private PlannedVisit planned(Visit visit) {
        return jdbcClient.sql(CUSTOMER).param("customerId", visit.customerId().getId())
                .query((rs, rowNum) -> new PlannedVisit(visit.visitDate(), visit.startTime(), visit.durationMinutes(),
                        location(rs), enums(rs.getArray("pets"), PetType.class)))
                .single();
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
