package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The 144-match league phase schedule.
 * Creator: the schedule contains its Fixtures (composition), so it creates them (UC-04 step 1.3.1).
 */
public class FixtureSchedule {

    public static final int TOTAL_FIXTURES = 144;
    public static final int MATCHDAYS = 8;

    private final String scheduleId;
    private final LocalDateTime generatedOn;
    private boolean isApproved;
    private final List<Fixture> fixtures = new ArrayList<>();

    public FixtureSchedule(String scheduleId, LocalDateTime generatedOn, boolean isApproved) {
        this.scheduleId = scheduleId;
        this.generatedOn = generatedOn;
        this.isApproved = isApproved;
    }

    /** Creates a fixture with a generated ID such as "MD3-07". */
    public Fixture createFixture(Club home, Club away, int matchday) {
        int sequence = 1;
        for (Fixture f : fixtures) {
            if (f.getMatchday() == matchday) {
                sequence++;
            }
        }
        return createFixture(String.format("MD%d-%02d", matchday, sequence), home, away, matchday, null, null);
    }

    /** Creates a fixture with a known ID, kick-off and venue (import and database load). */
    public Fixture createFixture(String fixtureId, Club home, Club away, int matchday,
                                 LocalDateTime kickOff, Venue venue) {
        if (isApproved) {
            throw new IllegalStateException("An approved schedule cannot be changed.");
        }
        if (fixtures.size() >= TOTAL_FIXTURES) {
            throw new IllegalStateException("The league phase has exactly " + TOTAL_FIXTURES + " fixtures.");
        }
        if (home == away) {
            throw new IllegalArgumentException("A club cannot play itself.");
        }
        if (matchday < 1 || matchday > MATCHDAYS) {
            throw new IllegalArgumentException("Matchday must be 1 to " + MATCHDAYS + ".");
        }
        Fixture f = new Fixture(fixtureId, matchday, kickOff, FixtureStatus.SCHEDULED, home, away,
                venue != null ? venue : home.getHomeVenue());
        fixtures.add(f);
        home.addFixture(f);
        away.addFixture(f);
        return f;
    }

    /** UC-04 step 7: the Admin approves the draft. */
    public void approve() {
        if (fixtures.size() != TOTAL_FIXTURES) {
            throw new IllegalStateException("Only a complete " + TOTAL_FIXTURES + "-fixture schedule can be approved (found "
                    + fixtures.size() + ").");
        }
        isApproved = true;
    }

    /** Used when loading an approved schedule from the database. */
    public void restoreApproval(boolean approved) {
        this.isApproved = approved;
    }

    public Fixture findFixture(String fixtureId) {
        for (Fixture f : fixtures) {
            if (f.getFixtureId().equals(fixtureId)) {
                return f;
            }
        }
        return null;
    }

    public List<Fixture> getFixturesByMatchday(int matchday) {
        List<Fixture> result = new ArrayList<>();
        for (Fixture f : fixtures) {
            if (f.getMatchday() == matchday) {
                result.add(f);
            }
        }
        return result;
    }

    public int countCompleted() {
        int n = 0;
        for (Fixture f : fixtures) {
            if (f.getStatus() == FixtureStatus.COMPLETED) {
                n++;
            }
        }
        return n;
    }

    public boolean isLeaguePhaseComplete() {
        return fixtures.size() == TOTAL_FIXTURES && countCompleted() == TOTAL_FIXTURES;
    }

    /** Fixtures in calendar order. */
    public List<Fixture> getFixtures() {
        List<Fixture> sorted = new ArrayList<>(fixtures);
        sorted.sort(Comparator.comparingInt(Fixture::getMatchday)
                .thenComparing(f -> f.getKickOff() == null ? LocalDateTime.MIN : f.getKickOff())
                .thenComparing(Fixture::getFixtureId));
        return Collections.unmodifiableList(sorted);
    }

    public String getScheduleId() { return scheduleId; }
    public LocalDateTime getGeneratedOn() { return generatedOn; }
    public int getTotalFixtures() { return fixtures.size(); }
    public boolean isApproved() { return isApproved; }
}
