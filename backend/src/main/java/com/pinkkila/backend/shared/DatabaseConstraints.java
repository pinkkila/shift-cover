package com.pinkkila.backend.shared;

import org.jspecify.annotations.Nullable;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

/** The database constraints the code reacts to by name, and how to tell which one refused a write. */
public final class DatabaseConstraints {

    /** No double booking: two non-cancelled visits of one cleaner can't overlap. */
    public static final String VISIT_CLEANER_OVERLAP = "ex_visit_cleaner_overlap";

    /** Two absences of one cleaner can't overlap. */
    public static final String ABSENCE_CLEANER_OVERLAP = "ex_absence_cleaner_overlap";

    private DatabaseConstraints() {
    }

    /**
     * The violated constraint's name, as the driver reports it; null if the database named none. Read from the
     * driver, never parsed from the message, which can also hold the row's values.
     */
    public static @Nullable String violatedBy(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof PSQLException psqlException) {
                ServerErrorMessage serverError = psqlException.getServerErrorMessage();
                return serverError != null ? serverError.getConstraint() : null;
            }
        }
        return null;
    }

}
