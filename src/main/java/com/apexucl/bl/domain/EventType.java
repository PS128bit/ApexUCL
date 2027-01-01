package com.apexucl.bl.domain;

/** Key match events an official can log (D5 enumeration). */
public enum EventType {
    GOAL(true),
    OWN_GOAL(true),
    PENALTY_GOAL(true),
    SUBSTITUTION(false);

    private final boolean scoring;

    EventType(boolean scoring) {
        this.scoring = scoring;
    }

    /** True when the event adds a goal to the scoreline. */
    public boolean isScoring() {
        return scoring;
    }
}
