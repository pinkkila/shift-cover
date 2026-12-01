package com.pinkkila.backend.absence;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * The body of {@code POST /api/absences}. Only the type, never a free-text reason. The dates' rules (not in the past,
 * at most 14 days) depend on today, so {@link AbsenceChecks} checks them with the injected Clock.
 */
record ReportAbsenceRequest(
        @NotNull(message = "Siivooja on pakollinen") Long cleanerId,
        @NotNull(message = "Alkamispäivä on pakollinen") LocalDate startDate,
        @NotNull(message = "Päättymispäivä on pakollinen") LocalDate endDate,
        @NotNull(message = "Poissaolon tyyppi on pakollinen") AbsenceType type) {
}
