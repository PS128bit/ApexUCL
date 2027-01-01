package com.apexucl.bl.domain;

/** Status of a league phase fixture (D5 enumeration). */
public enum FixtureStatus {
    SCHEDULED,
    RESCHEDULED,
    IN_PROGRESS,
    COMPLETED;

    /** A result can only be recorded for a fixture that has not been completed yet. */
    public boolean acceptsResult() {
        return this != COMPLETED;
    }
}
