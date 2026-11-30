package com.pinkkila.backend.demo;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Every start writes a fresh demo for today, so a new deploy or a restarted container never shows stale data. */
@Component
class DemoDataStartup {

    private final DemoDataService demoDataService;

    DemoDataStartup(DemoDataService demoDataService) {
        this.demoDataService = demoDataService;
    }

    @EventListener(ApplicationReadyEvent.class)
    void resetOnStartup() {
        demoDataService.reset("startup");
    }

}
