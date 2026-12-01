package com.pinkkila.backend.demo;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DemoController {

    private final ScenarioQuery scenarioQuery;
    private final DemoDataService demoDataService;

    DemoController(ScenarioQuery scenarioQuery, DemoDataService demoDataService) {
        this.scenarioQuery = scenarioQuery;
        this.demoDataService = demoDataService;
    }

    @GetMapping("/api/demo/scenario")
    DemoScenario scenario() {
        return scenarioQuery.current();
    }

    /**
     * "Nollaa demo": the same reset as on startup and every night, for everyone. 204 with nothing to return, because
     * a reset changes every ID and the client fetches everything again. Anyone may reset the shared demo by design,
     * since the button does it, so a request from another site can do nothing a visitor can't.
     */
    @PostMapping("/api/demo/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset() {
        demoDataService.reset("manual");
    }

}
