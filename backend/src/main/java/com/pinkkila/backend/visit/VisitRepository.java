package com.pinkkila.backend.visit;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

import java.time.LocalDate;
import java.util.List;

public interface VisitRepository extends ListCrudRepository<Visit, Long> {

    /**
     * The cleaner's visits from {@code startDate} to {@code endDate}, both inclusive, that aren't cancelled, in time
     * order. Also the ones where the cleaner is the tuuraaja: the visits an absence leaves open.
     */
    @Query("""
            SELECT * FROM visit
            WHERE assigned_cleaner_id = :cleanerId
              AND visit_date BETWEEN :startDate AND :endDate
              AND status <> 'CANCELLED'
            ORDER BY visit_date, start_time""")
    List<Visit> findNotCancelledAssignedTo(long cleanerId, LocalDate startDate, LocalDate endDate);

}
