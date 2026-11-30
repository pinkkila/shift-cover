package com.pinkkila.backend;

import com.pinkkila.backend.shared.ClockConfig;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.LocalDateTime;

/** Replaces the application's Clock with a {@link MutableClock} in Helsinki time, starting on Monday 30.11.2026. */
@TestConfiguration(proxyBeanMethods = false)
public class MutableClockConfiguration {

    @Bean
    @Primary
    MutableClock mutableClock() {
        return new MutableClock(LocalDateTime.of(2026, 11, 30, 10, 0), ClockConfig.ZONE);
    }

}
