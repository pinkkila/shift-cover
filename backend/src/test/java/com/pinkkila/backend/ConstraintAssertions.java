package com.pinkkila.backend;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Checks that the database, not something else, rejected a write, and which constraint did it. The constraint name
 * comes from the driver, the same way the error handler will read it.
 */
public final class ConstraintAssertions {

    public static final String CHECK_VIOLATION = "23514";
    public static final String EXCLUSION_VIOLATION = "23P01";

    private ConstraintAssertions() {
    }

    public static void assertViolates(String sqlState, String constraint, ThrowingCallable write) {
        assertThatThrownBy(write)
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause()
                .isInstanceOfSatisfying(PSQLException.class, ex -> {
                    assertThat(ex.getSQLState()).isEqualTo(sqlState);
                    ServerErrorMessage serverError = ex.getServerErrorMessage();
                    assertThat(serverError).isNotNull();
                    assertThat(serverError.getConstraint()).isEqualTo(constraint);
                });
    }

}
