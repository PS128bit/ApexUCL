package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The outcome of a compliance audit of a schedule (UC-05).
 * Creator of its ConstraintViolations; Information Expert for whether the schedule is compliant.
 */
public class ValidationReport {

    private final String reportId;
    private final LocalDateTime runOn;
    private final FixtureSchedule schedule;
    private final List<ConstraintViolation> violations = new ArrayList<>();
    private final List<String> rulesChecked = new ArrayList<>();

    public ValidationReport(String reportId, LocalDateTime runOn, FixtureSchedule schedule) {
        this.reportId = reportId;
        this.runOn = runOn;
        this.schedule = schedule;
    }

    /** UC-05 extension 3a/4a: records one broken rule. */
    public ConstraintViolation addViolation(String type, String description, Fixture fixture) {
        ConstraintViolation v = new ConstraintViolation(type, description, fixture);
        violations.add(v);
        return v;
    }

    public void recordRuleChecked(String ruleName) {
        rulesChecked.add(ruleName);
    }

    public boolean isCompliant() {
        return violations.isEmpty();
    }

    public int getViolationCount() {
        return violations.size();
    }

    public String getSummary() {
        return isCompliant()
                ? "Validation Successful: 100% UEFA Compliant (" + schedule.getTotalFixtures() + " fixtures, "
                    + rulesChecked.size() + " rules)"
                : getViolationCount() + " constraint violation(s) found - recalculate the schedule.";
    }

    public String getReportId() { return reportId; }
    public LocalDateTime getRunOn() { return runOn; }
    public FixtureSchedule getSchedule() { return schedule; }
    public List<ConstraintViolation> getViolations() { return Collections.unmodifiableList(violations); }
    public List<String> getRulesChecked() { return Collections.unmodifiableList(rulesChecked); }
}
