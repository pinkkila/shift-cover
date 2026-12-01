package com.pinkkila.backend.visit;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * The answer of a change to a visit: the visit as it is now, with the version a next change must send, and the
 * message drafted for the customer. The customer's phone number is only here, for the message dialog; the day board
 * never carries it.
 */
record VisitChangeResponse(
        long id,
        int version,
        LocalDate date,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        VisitStatus status,
        CleanerName assignedCleaner,
        CustomerMessage customerMessage) {

    record CleanerName(long id, String firstName) {
    }

    /** Who to send the message to, and the text. Neither is stored. */
    record CustomerMessage(String firstName, String phone, String text) {
    }

    static VisitChangeResponse from(VisitService.VisitChange change) {
        Visit visit = change.visit();
        return new VisitChangeResponse(visit.id(), visit.version(), visit.visitDate(), visit.startTime(),
                visit.status(),
                new CleanerName(change.assignedCleaner().id(), change.assignedCleaner().firstName()),
                new CustomerMessage(change.customer().firstName(), change.customer().phone(),
                        change.customerMessage()));
    }

}
