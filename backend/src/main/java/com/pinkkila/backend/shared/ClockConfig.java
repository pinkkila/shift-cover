package com.pinkkila.backend.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * The one source of time: everything that needs "now" or "today" injects this Clock, and tests replace it with a
 * clock they move by hand.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    /** A String too, for annotations such as {@code @Scheduled(zone = ...)}. */
    public static final String ZONE_ID = "Europe/Helsinki";
    public static final ZoneId ZONE = ZoneId.of(ZONE_ID);

    /**
     * Helsinki time, never the system zone: the containers run in UTC, where midnight in Helsinki is still the
     * previous day.
     */
    @Bean
    Clock clock() {
        return Clock.system(ZONE);
    }

}
