package com.pinkkila.backend.shared;

/**
 * The cleaner already has an absence on some of the reported days. Becomes 409 ABSENCE_EXISTS, the same as when
 * the database's exclusion constraint catches two reports racing past the service's check.
 */
public class AbsenceAlreadyExistsException extends RuntimeException {

    public AbsenceAlreadyExistsException(long cleanerId) {
        super("Cleaner " + cleanerId + " already has an overlapping absence");
    }

}
