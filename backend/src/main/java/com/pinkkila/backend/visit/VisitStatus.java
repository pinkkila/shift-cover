package com.pinkkila.backend.visit;

/** The history of a visit is in its change events, not in extra status values. */
public enum VisitStatus {

    SCHEDULED,

    /** The assigned cleaner is absent: the visit needs a tuuraaja, a new time or a cancellation. */
    NEEDS_REASSIGNMENT,

    /** No longer blocks the cleaner's time, and can't be changed any more. */
    CANCELLED

}
