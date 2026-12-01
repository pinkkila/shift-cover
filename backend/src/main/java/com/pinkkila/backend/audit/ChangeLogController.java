package com.pinkkila.backend.audit;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

@RestController
class ChangeLogController {

    private final ChangeLogQuery changeLogQuery;
    private final Clock clock;

    ChangeLogController(ChangeLogQuery changeLogQuery, Clock clock) {
        this.changeLogQuery = changeLogQuery;
        this.clock = clock;
    }

    /** Muutosloki: the newest changes first, at most 100, with the times in the Clock's zone. */
    @GetMapping("/api/events")
    ChangeLog events() {
        return new ChangeLog(changeLogQuery.newest(clock.getZone()));
    }

}
