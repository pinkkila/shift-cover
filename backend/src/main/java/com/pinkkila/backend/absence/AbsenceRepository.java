package com.pinkkila.backend.absence;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

import java.time.LocalDate;

public interface AbsenceRepository extends ListCrudRepository<Absence, Long> {

    /** The same test as the exclusion constraint: two inclusive ranges overlap if each starts before the other ends. */
    @Query("""
            SELECT EXISTS (
                SELECT 1 FROM absence
                WHERE cleaner_id = :cleanerId AND start_date <= :endDate AND end_date >= :startDate
            )""")
    boolean existsOverlapping(long cleanerId, LocalDate startDate, LocalDate endDate);

}
