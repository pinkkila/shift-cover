package com.pinkkila.backend.demo;

import java.time.LocalDate;

/**
 * The response of {@code GET /api/demo/scenario}: who the scenario is about and on which date. The board opens on
 * this date, so the frontend never works out "today" from the device clock. Milestone 2 adds the state for the
 * "Kokeile näin" hint.
 */
public record DemoScenario(long cleanerId, String cleanerFirstName, LocalDate date) {
}
