package com.apexucl.bl.service;

import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.ValidationReport;

/**
 * One UEFA scheduling rule (UC-05).
 * Polymorphism / Protected Variations: new rules plug in without changing ScheduleValidator.
 */
public interface FixtureConstraint {

    /** Checks the schedule and adds a violation to the report for every clash found. */
    void check(FixtureSchedule schedule, ValidationReport report);

    /** Rule name shown in the audit report. */
    String getName();
}
