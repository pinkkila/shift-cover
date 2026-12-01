package com.pinkkila.backend.shared;

import com.pinkkila.backend.scheduling.ScheduleRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The scheduling rules as a bean, so the services get them through their constructors and a test can replace them.
 * Registered here, so the {@code scheduling} package stays free of Spring.
 */
@Configuration(proxyBeanMethods = false)
public class ScheduleRulesConfig {

    @Bean
    ScheduleRules scheduleRules() {
        return new ScheduleRules();
    }

}
