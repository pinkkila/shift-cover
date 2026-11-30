package com.pinkkila.backend.demo;

import com.pinkkila.backend.customer.ContractFrequency;

import java.time.LocalDate;
import java.time.LocalTime;

/** A contract in the generated data. {@code firstVisitDate} is its first occurrence inside the visit window. */
record DemoContract(
        int key,
        int customerKey,
        int cleanerKey,
        ContractFrequency frequency,
        LocalDate firstVisitDate,
        LocalTime startTime,
        int durationMinutes) {
}
