package com.pinkkila.backend.demo;

import java.time.LocalDate;

/**
 * The response of {@code GET /api/demo/scenario}: who the scenario is about, on which date, and how far it has got.
 * The board opens on this date, so the frontend never works out "today" from the device clock, and the "Kokeile
 * näin" hint changes with the state.
 */
public record DemoScenario(long cleanerId, String cleanerFirstName, LocalDate date, ScenarioState state) {
}
