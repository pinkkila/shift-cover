package com.pinkkila.backend.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Only the scheduling configuration in a minimal context: no database, and a fake service that records calls. */
class DemoSchedulingConfigTests {

    private final List<String> resetTriggers = new ArrayList<>();

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(DemoSchedulingConfig.class)
            .withBean(DemoDataService.class, () -> new DemoDataService(null, null, null, null, null, null) {
                @Override
                public void reset(String trigger) {
                    resetTriggers.add(trigger);
                }
            });

    @Test
    void byDefaultThereIsNoJobAndNoScheduler() {
        contextRunner.run(context -> {
            assertThat(context).doesNotHaveBean(DemoResetJob.class);
            assertThat(context).doesNotHaveBean(ScheduledAnnotationBeanPostProcessor.class);
        });
    }

    @Test
    void withTheNightlyResetEnabledTheJobResetsWithTheNightlyTrigger() {
        contextRunner.withPropertyValues("app.demo.nightly-reset.enabled=true").run(context -> {
            assertThat(context).hasSingleBean(DemoResetJob.class);
            assertThat(context).hasSingleBean(ScheduledAnnotationBeanPostProcessor.class);

            context.getBean(DemoResetJob.class).resetNightly();

            assertThat(resetTriggers).containsExactly("nightly");
        });
    }

}
