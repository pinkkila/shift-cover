package com.pinkkila.backend.scheduling;

/** What a reason is about, so the tests can find it without parsing the Finnish text. */
public enum ReasonCode {

    /** "Käynyt asiakkaalla 2 kertaa": continuity and trust. Only when the cleaner has been there. */
    VISITED_BEFORE,

    /** "1,2 km edellisestä kohteesta" or "2,8 km kotoa". */
    DISTANCE,

    /** "Ei muita käyntejä samana päivänä", "1 muu käynti …", "2 muuta käyntiä …". */
    DAY_LOAD

}
