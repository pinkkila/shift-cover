package com.pinkkila.backend.visit;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

}
