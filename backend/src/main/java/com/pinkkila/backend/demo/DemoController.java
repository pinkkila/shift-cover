package com.pinkkila.backend.demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DemoController {

    private final ScenarioQuery scenarioQuery;

    DemoController(ScenarioQuery scenarioQuery) {
        this.scenarioQuery = scenarioQuery;
    }

    @GetMapping("/api/demo/scenario")
    DemoScenario scenario() {
        return scenarioQuery.current();
    }

}
