package com.pinkkila.backend.absence;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.pinkkila.backend.visit.Visit;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * The 201 answer to {@code POST /api/absences}: the toast needs the number of open visits, and the panel refetches
 * anyway. The absence type isn't here, so it can't leak.
 */
record ReportAbsenceResponse(long absenceId, List<AffectedVisit> affectedVisits) {

    record AffectedVisit(long id, LocalDate date, @JsonFormat(pattern = "HH:mm") LocalTime startTime) {
    }

    static ReportAbsenceResponse from(AbsenceService.ReportedAbsence reported) {
        return new ReportAbsenceResponse(reported.absence().id(),
                reported.flaggedVisits().stream().map(ReportAbsenceResponse::affected).toList());
    }

    private static AffectedVisit affected(Visit visit) {
        return new AffectedVisit(visit.id(), visit.visitDate(), visit.startTime());
    }

}
