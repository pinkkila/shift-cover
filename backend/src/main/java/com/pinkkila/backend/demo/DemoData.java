package com.pinkkila.backend.demo;

import java.util.List;

/** The planned demo data in memory, linked by local keys. Nothing here has touched the database. */
record DemoData(
        List<DemoCleaner> cleaners,
        List<DemoCustomer> customers,
        List<DemoContract> contracts,
        List<DemoVisit> visits) {
}
