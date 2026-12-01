package com.pinkkila.backend.visit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class VisitController {

    private final VisitService visitService;

    VisitController(VisitService visitService) {
        this.visitService = visitService;
    }

    /**
     * 200 with the ranked suggestions, 404 for an unknown visit (perhaps gone in a reset), or 422 when nobody may be
     * suggested: a visit with its regular cleaner, a cancelled one, or one on a past day.
     */
    @GetMapping("/api/visits/{id}/substitutes")
    SubstitutesResponse substitutes(@PathVariable long id) {
        return SubstitutesResponse.from(visitService.substitutes(id));
    }

    /**
     * 200 with the visit as it is now and the customer's message; 400 (missing field), 404 (unknown visit or
     * cleaner), 409 (a stale version, or the cleaner was booked by a concurrent change) or 422 (the checks and rules,
     * all in {@code violations[]}).
     */
    @PostMapping("/api/visits/{id}/reassign")
    VisitChangeResponse reassign(@PathVariable long id, @Valid @RequestBody ReassignRequest request) {
        return VisitChangeResponse.from(visitService.reassign(id, request.cleanerId(), request.version()));
    }

    /**
     * 200 with free times for the visit's vakiosiivooja, from the next weekday on; 400 for {@code days} outside 1-28,
     * 404 for an unknown visit, or 422 for a cancelled visit or one on a past day.
     */
    @GetMapping("/api/visits/{id}/reschedule-options")
    RescheduleOptionsResponse rescheduleOptions(
            @PathVariable long id,
            @RequestParam(defaultValue = "28") @Min(value = 1, message = "Vähintään 1 päivä")
            @Max(value = 28, message = "Enintään 28 päivää") int days) {
        return RescheduleOptionsResponse.from(visitService.rescheduleOptions(id, days));
    }

    /**
     * 200 with the visit at its new time, back on its vakiosiivooja, and the customer's message; 400, 404, 409 or 422
     * as for reassign. Also the normal "siirrä käynti" from the board.
     */
    @PostMapping("/api/visits/{id}/reschedule")
    VisitChangeResponse reschedule(@PathVariable long id, @Valid @RequestBody RescheduleRequest request) {
        return VisitChangeResponse.from(
                visitService.reschedule(id, request.date(), request.startTime(), request.version()));
    }

    /**
     * 200 with the cancelled visit and the customer's message; 400 (missing version), 404 (unknown visit), 409 (a
     * stale version) or 422 (not an open visit, already cancelled, or on a past day).
     */
    @PostMapping("/api/visits/{id}/cancel")
    VisitChangeResponse cancel(@PathVariable long id, @Valid @RequestBody CancelVisitRequest request) {
        return VisitChangeResponse.from(visitService.cancel(id, request.version()));
    }

}
