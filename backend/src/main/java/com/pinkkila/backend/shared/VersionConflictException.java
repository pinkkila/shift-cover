package com.pinkkila.backend.shared;

/**
 * The client sent the version of a screen that is no longer current: someone changed the visit since, or an
 * absence left it open. Becomes 409 VERSION_CONFLICT, the same as a concurrent save caught by {@code @Version}.
 */
public class VersionConflictException extends RuntimeException {

    public VersionConflictException(long visitId) {
        super("Visit " + visitId + " has changed since the client loaded it");
    }

}
