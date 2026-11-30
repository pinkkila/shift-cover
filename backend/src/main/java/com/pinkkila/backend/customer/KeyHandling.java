package com.pinkkila.backend.customer;

/**
 * How a cleaner gets in. Only the type is stored, never a key box or door code. It is information for the
 * supervisor, not a scheduling rule.
 */
public enum KeyHandling {

    /** Avain toimistolla: the regular cleaner has their own key, and the office keeps a spare for a substitute. */
    AT_OFFICE,

    /** Asiakas kotona: the customer opens the door. */
    CUSTOMER_HOME,

    /** Avainboksi: any cleaner can get in. The code is given outside the system. */
    KEY_BOX

}
