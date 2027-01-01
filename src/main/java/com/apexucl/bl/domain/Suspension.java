package com.apexucl.bl.domain;

/** A ban triggered by cards (UC-09). It covers matchdays start .. start + matchesBanned - 1. */
public class Suspension {

    private final String suspensionId;
    private final String reason;
    private final int matchesBanned;
    private final int startMatchday;
    private boolean isActive;
    private final DisciplinaryRecord triggeredBy;

    public Suspension(String suspensionId, String reason, int matchesBanned,
                      int startMatchday, boolean isActive, DisciplinaryRecord triggeredBy) {
        if (matchesBanned < 1) {
            throw new IllegalArgumentException("A suspension bans at least one match.");
        }
        this.suspensionId = suspensionId;
        this.reason = reason;
        this.matchesBanned = matchesBanned;
        this.startMatchday = startMatchday;
        this.isActive = isActive;
        this.triggeredBy = triggeredBy;
    }

    public boolean covers(int matchday) {
        return isActive && matchday >= startMatchday && matchday < startMatchday + matchesBanned;
    }

    public void lift() {
        isActive = false;
    }

    public String getSuspensionId() { return suspensionId; }
    public String getReason() { return reason; }
    public int getMatchesBanned() { return matchesBanned; }
    public int getStartMatchday() { return startMatchday; }
    public boolean isActive() { return isActive; }
    public DisciplinaryRecord getTriggeredBy() { return triggeredBy; }
}
