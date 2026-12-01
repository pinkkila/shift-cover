package com.pinkkila.backend.dayboard;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;

@RestController
class DayBoardController {

    private final DayBoardQuery dayBoardQuery;
    private final OpenVisitsQuery openVisitsQuery;
    private final Clock clock;

    DayBoardController(DayBoardQuery dayBoardQuery, OpenVisitsQuery openVisitsQuery, Clock clock) {
        this.dayBoardQuery = dayBoardQuery;
        this.openVisitsQuery = openVisitsQuery;
        this.clock = clock;
    }

    /** ISO dates only ({@code 2026-11-30}): anything else is a 400 MALFORMED_REQUEST. */
    @GetMapping("/api/day")
    DayBoard day(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return dayBoardQuery.forDate(date, LocalDate.now(clock));
    }

    /** The Avoimet käynnit panel: every open visit from today on, the most urgent first. */
    @GetMapping("/api/open-visits")
    OpenVisits openVisits() {
        return new OpenVisits(openVisitsQuery.from(LocalDate.now(clock)));
    }

}
