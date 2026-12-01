package com.pinkkila.backend.visit;

/**
 * The answer of {@code POST /api/visits/{id}/reassign}: the visit as it is now, with the version a next change must
 * send. Milestone 3 adds the drafted customer message.
 */
record ReassignResponse(long id, int version, VisitStatus status, CleanerName assignedCleaner) {

    record CleanerName(long id, String firstName) {
    }

    static ReassignResponse from(VisitService.Reassigned reassigned) {
        Visit visit = reassigned.visit();
        return new ReassignResponse(visit.id(), visit.version(), visit.status(),
                new CleanerName(reassigned.tuuraaja().id(), reassigned.tuuraaja().firstName()));
    }

}
