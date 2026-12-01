package com.pinkkila.backend.absence;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AbsenceController {

    private final AbsenceService absenceService;

    AbsenceController(AbsenceService absenceService) {
        this.absenceService = absenceService;
    }

    /** 201, or 400 (missing field), 404 (unknown cleaner), 409 (overlapping absence) or 422 (the dates' rules). */
    @PostMapping("/api/absences")
    @ResponseStatus(HttpStatus.CREATED)
    ReportAbsenceResponse report(@Valid @RequestBody ReportAbsenceRequest request) {
        return ReportAbsenceResponse.from(absenceService.report(request.cleanerId(), request.startDate(),
                request.endDate(), request.type()));
    }

}
