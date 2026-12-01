package com.pinkkila.backend.shared;

import com.pinkkila.backend.scheduling.Violation;

import java.util.List;

/**
 * A change that breaks an action check or a scheduling rule. Becomes 422 RULE_VIOLATION, with the violations' codes
 * and Finnish messages in {@code violations[]}.
 */
public class RuleViolationException extends RuntimeException {

    private final List<Violation> violations;

    public RuleViolationException(List<Violation> violations) {
        super("Rule violations: " + violations.stream().map(violation -> violation.code().name()).toList());
        if (violations.isEmpty()) {
            throw new IllegalArgumentException("A rule violation needs at least one violation");
        }
        this.violations = List.copyOf(violations);
    }

    /** For the checks, which return an empty list when everything is allowed. */
    public static void throwIfAny(List<Violation> violations) {
        if (!violations.isEmpty()) {
            throw new RuleViolationException(violations);
        }
    }

    public List<Violation> violations() {
        return violations;
    }

}
