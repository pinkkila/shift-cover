package com.pinkkila.backend.absence;

/**
 * Needed in real use for payroll, so it is stored, but the board shows "Poissa" for every type, and the change log
 * and customer messages never name it.
 */
public enum AbsenceType {

    /** Sairauspoissaolo. */
    SICK_LEAVE,

    /** Tilapäinen hoitovapaa: names the leave, not the child's illness. */
    CHILD_CARE_LEAVE,

    /** Loma. */
    VACATION,

    /** Muu poissaolo. */
    OTHER

}
