package com.pinkkila.backend.dayboard;

import java.util.List;

/**
 * The response of {@code GET /api/open-visits}, by date and start time. An object rather than a bare array, so a
 * field can be added later without breaking the frontend's schema.
 */
public record OpenVisits(List<VisitView> visits) {
}
