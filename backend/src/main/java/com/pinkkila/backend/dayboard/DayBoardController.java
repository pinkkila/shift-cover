package com.pinkkila.backend.dayboard;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
class DayBoardController {

    private final DayBoardQuery dayBoardQuery;

    DayBoardController(DayBoardQuery dayBoardQuery) {
        this.dayBoardQuery = dayBoardQuery;
    }

    /** ISO dates only ({@code 2026-11-30}): anything else is a 400 MALFORMED_REQUEST. */
    @GetMapping("/api/day")
    DayBoard day(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return dayBoardQuery.forDate(date);
    }

}
