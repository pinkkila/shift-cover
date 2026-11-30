package com.pinkkila.backend.demo;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Scheduling exists only with {@code app.demo.nightly-reset.enabled=true} (set in application-prod.yaml). Without
 * it there is no scheduler and no {@link DemoResetJob}, so the reset never runs on its own in development or tests.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("app.demo.nightly-reset.enabled")
@EnableScheduling
class DemoSchedulingConfig {

    @Bean
    DemoResetJob demoResetJob(DemoDataService demoDataService) {
        return new DemoResetJob(demoDataService);
    }

}
