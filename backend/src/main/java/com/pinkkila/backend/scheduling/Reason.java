package com.pinkkila.backend.scheduling;

/** Why a cleaner is suggested, in the Finnish the supervisor reads. The score itself is never shown. */
public record Reason(ReasonCode code, String text) {
}
