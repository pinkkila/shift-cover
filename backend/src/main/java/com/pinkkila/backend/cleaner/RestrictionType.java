package com.pinkkila.backend.cleaner;

public enum RestrictionType {

    NO_DOGS("Ei koirakohteita"),
    NO_CATS("Ei kissakohteita");

    private final String label;

    RestrictionType(String label) {
        this.label = label;
    }

    /** The Finnish text the supervisor sees, also as the PET_RESTRICTION message. */
    public String label() {
        return label;
    }

}
