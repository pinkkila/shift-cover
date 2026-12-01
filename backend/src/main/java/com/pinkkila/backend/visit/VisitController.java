package com.pinkkila.backend.visit;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

}
