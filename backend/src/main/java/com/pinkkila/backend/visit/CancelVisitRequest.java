package com.pinkkila.backend.visit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * The body of {@code POST /api/visits/{id}/cancel}: only the version of the visit the supervisor saw, so a stale
 * screen gets a 409 instead of cancelling a visit that has changed since.
 */
record CancelVisitRequest(
        @NotNull(message = "Versio on pakollinen") @PositiveOrZero(message = "Virheellinen versio") Integer version) {
}
