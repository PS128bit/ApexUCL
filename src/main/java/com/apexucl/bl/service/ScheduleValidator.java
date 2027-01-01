package com.apexucl.bl.service;

import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.ValidationReport;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Fabrication that runs every FixtureConstraint against a schedule (UC-05).
 * It never checks which rule it is calling: each rule's check() is called through the interface.
 */
public class ScheduleValidator {

    private final List<FixtureConstraint> rules;

    public ScheduleValidator(List<FixtureConstraint> rules) {
        if (rules == null || rules.isEmpty()) {
            throw new IllegalArgumentException("At least one rule is required.");
        }
        this.rules = new ArrayList<>(rules);
    }

    /** UC-05 step 1.1: creates the report and runs each rule on the schedule. */
    public ValidationReport validate(FixtureSchedule schedule) {
        if (schedule == null) {
            throw new IllegalStateException("Generate a schedule before running the audit.");
        }
        ValidationReport report = new ValidationReport("VR-" + System.currentTimeMillis(),
                LocalDateTime.now(), schedule);
        for (FixtureConstraint rule : rules) {
            rule.check(schedule, report);
            report.recordRuleChecked(rule.getName());
        }
        return report;
    }

    public List<FixtureConstraint> getRules() {
        return List.copyOf(rules);
    }
}
