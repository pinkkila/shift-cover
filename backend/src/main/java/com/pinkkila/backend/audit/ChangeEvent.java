package com.pinkkila.backend.audit;

import com.pinkkila.backend.absence.Absence;
import com.pinkkila.backend.visit.Visit;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.mapping.AggregateReference;

import java.time.Instant;

/**
 * One entry of the change log (Muutosloki): the domain audit trail the supervisor sees. It refers to a visit, an
 * absence or both, and its summary never names the absence type.
 */
public record ChangeEvent(
        @Id @Nullable Long id,
        @Nullable AggregateReference<Visit, Long> visitId,
        @Nullable AggregateReference<Absence, Long> absenceId,
        ChangeEventType type,
        String actor,
        String summary,
        // From the injected Clock.
        Instant createdAt) {

    /** The demo has no login, so every change is made by the same supervisor. */
    public static final String DEMO_ACTOR = "Työnjohtaja (demo)";

}
