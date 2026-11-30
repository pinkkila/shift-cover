package com.pinkkila.backend.demo;

import com.pinkkila.backend.shared.ClockConfig;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Resets the demo every night at midnight in Helsinki. The data and Aino's scenario are built for one "today", so
 * a later run would leave the hours after midnight on a day without a scenario. Midnight also stays clear of the
 * daylight saving change, which happens between 03:00 and 04:00 in Finland.
 *
 * <p>A bean only when {@code app.demo.nightly-reset.enabled=true} (the prod profile), see
 * {@link DemoSchedulingConfig}, so tests never run it; they call the reset directly.
 */
class DemoResetJob {

    private final DemoDataService demoDataService;

    DemoResetJob(DemoDataService demoDataService) {
        this.demoDataService = demoDataService;
    }

    @Scheduled(cron = "0 0 0 * * *", zone = ClockConfig.ZONE_ID)
    void resetNightly() {
        demoDataService.reset("nightly");
    }

}
