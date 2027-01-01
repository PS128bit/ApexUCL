package com.apexucl.bl.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/**
 * A single league phase match.
 * Information Expert for its own date, venue and status; Creator of its MatchResult.
 */
public class Fixture {

    private final String fixtureId;
    private final int matchday;
    private LocalDateTime kickOff;
    private FixtureStatus status;
    private final Club homeClub;
    private final Club awayClub;
    private Venue venue;
    private MatchResult result; // 0..1

    public Fixture(String fixtureId, int matchday, LocalDateTime kickOff, FixtureStatus status,
                   Club homeClub, Club awayClub, Venue venue) {
        this.fixtureId = Objects.requireNonNull(fixtureId);
        this.matchday = matchday;
        this.kickOff = kickOff;
        this.status = status == null ? FixtureStatus.SCHEDULED : status;
        this.homeClub = Objects.requireNonNull(homeClub);
        this.awayClub = Objects.requireNonNull(awayClub);
        this.venue = venue;
    }

    /** UC-06 step 6: moves the fixture to a new date, kick-off time and venue. */
    public void reschedule(LocalDate date, LocalTime time, Venue newVenue) {
        if (status == FixtureStatus.COMPLETED) {
            throw new IllegalStateException("A completed fixture cannot be rescheduled.");
        }
        if (date == null || time == null) {
            throw new IllegalArgumentException("Enter both a date and a kick-off time.");
        }
        this.kickOff = LocalDateTime.of(date, time);
        if (newVenue != null) {
            this.venue = newVenue;
        }
    }

    /** Sets the kick-off assigned by the fixture generator. */
    public void assignKickOff(LocalDateTime kickOff) {
        this.kickOff = kickOff;
    }

    /**
     * UC-07 step 2.1: creates the (not yet final) result for this fixture.
     * Entering the score again updates the same draft.
     */
    public MatchResult createResult(int homeGoals, int awayGoals) {
        if (!status.acceptsResult()) {
            throw new IllegalStateException("A result has already been confirmed for " + this + ".");
        }
        if (result != null && !result.isFinal()) {
            result.updateScore(homeGoals, awayGoals);
        } else {
            result = new MatchResult(this, homeGoals, awayGoals);
        }
        return result;
    }

    /** Drops an unconfirmed result when the official cancels the entry. */
    public void discardDraftResult() {
        if (result != null && !result.isFinal()) {
            result = null;
        }
    }

    /** Used when loading a confirmed result from the database. */
    public void restoreResult(MatchResult confirmed) {
        this.result = confirmed;
    }

    public void setStatus(FixtureStatus status) {
        this.status = Objects.requireNonNull(status);
    }

    public boolean involves(Club club) {
        return club == homeClub || club == awayClub;
    }

    public Club getOpponentOf(Club club) {
        return club == homeClub ? awayClub : homeClub;
    }

    public boolean isHome(Club club) {
        return club == homeClub;
    }

    public String getFixtureId() { return fixtureId; }
    public int getMatchday() { return matchday; }
    public LocalDateTime getKickOff() { return kickOff; }
    public FixtureStatus getStatus() { return status; }
    public Club getHomeClub() { return homeClub; }
    public Club getAwayClub() { return awayClub; }
    public Venue getVenue() { return venue; }
    public MatchResult getResult() { return result; }

    /** Only a confirmed result counts towards the table. */
    public boolean hasFinalResult() {
        return result != null && result.isFinal();
    }

    public String getScoreline() {
        return hasFinalResult() ? result.getHomeGoals() + " - " + result.getAwayGoals() : "vs";
    }

    @Override
    public String toString() {
        return homeClub.getName() + " vs " + awayClub.getName() + " (MD" + matchday + ")";
    }
}
