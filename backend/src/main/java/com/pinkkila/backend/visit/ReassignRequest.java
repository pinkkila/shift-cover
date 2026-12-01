package com.pinkkila.backend.visit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * The body of {@code POST /api/visits/{id}/reassign}: the chosen tuuraaja, and the version of the visit the
 * supervisor saw, so a stale screen gets a 409 instead of changing the visit.
 */
record ReassignRequest(
        @NotNull(message = "Tuuraaja on pakollinen") Long cleanerId,
        @NotNull(message = "Versio on pakollinen") @PositiveOrZero(message = "Virheellinen versio") Integer version) {
}
