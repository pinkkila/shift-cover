package com.pinkkila.backend.dayboard;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.pinkkila.backend.customer.KeyHandling;
import com.pinkkila.backend.customer.PetType;
import com.pinkkila.backend.visit.VisitStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * One visit as the board, the Avoimet käynnit panel and the visit dialog show it: the same shape in
 * {@code /api/day} and {@code /api/open-visits}, so the dialog opens from either without a third endpoint. Only what
 * the dialog shows. The customer's phone number comes only in the answer of a change, for the message dialog, and
 * nothing here can name an absence type.
 *
 * @param version what a change must send back, so a stale screen gets a 409
 * @param substitute the assigned cleaner isn't the regular one ("Tuuraaja" on the board)
 */
public record VisitView(
        long id,
        int version,
        LocalDate date,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        VisitStatus status,
        boolean substitute,
        CleanerName assignedCleaner,
        CleanerName regularCleaner,
        CustomerDetails customer) {

    public record CleanerName(long id, String firstName) {
    }

    /** {@code notes} is an empty string when there are none. */
    public record CustomerDetails(
            String firstName,
            String lastName,
            String streetAddress,
            String postalCode,
            String city,
            KeyHandling keyHandling,
            String notes,
            List<PetType> pets) {
    }

}
