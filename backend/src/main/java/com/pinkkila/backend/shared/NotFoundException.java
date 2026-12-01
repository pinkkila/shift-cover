package com.pinkkila.backend.shared;

/**
 * An ID that doesn't exist, perhaps no longer: the demo is reset every night. Becomes 404 NOT_FOUND. The message is
 * for the log only and holds just the kind and the ID.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String kind, long id) {
        super(kind + " " + id + " not found");
    }

}
