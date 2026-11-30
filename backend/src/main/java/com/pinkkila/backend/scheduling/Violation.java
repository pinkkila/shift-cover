package com.pinkkila.backend.scheduling;

/** A broken rule, with the Finnish message the supervisor sees. */
public record Violation(ViolationCode code, String message) {

    public static Violation of(ViolationCode code) {
        return new Violation(code, code.message());
    }

}
