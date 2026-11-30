package com.pinkkila.backend;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** A Clock that tests set and move by hand, so they control "now" and never sleep. */
public final class MutableClock extends Clock {

    private final ZoneId zone;
    private volatile Instant instant;

    public MutableClock(LocalDateTime localDateTime, ZoneId zone) {
        this.zone = zone;
        this.instant = localDateTime.atZone(zone).toInstant();
    }

    /** Sets the clock to a local date and time in its zone. */
    public void set(LocalDateTime localDateTime) {
        this.instant = localDateTime.atZone(zone).toInstant();
    }

    public void advance(Duration duration) {
        this.instant = instant.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId otherZone) {
        return Clock.fixed(instant, otherZone);
    }

    @Override
    public Instant instant() {
        return instant;
    }

}
