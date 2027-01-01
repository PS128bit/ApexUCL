package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The final scoreline of a fixture (UC-07).
 * Creator: a result includes its MatchEvents (composition), so it creates them.
 */
public class MatchResult {

    public static final int MAX_GOALS = 30;

    private final Fixture fixture;
    private int homeGoals;
    private int awayGoals;
    private boolean isFinal;
    private LocalDateTime recordedAt;
    private final List<MatchEvent> events = new ArrayList<>();

    MatchResult(Fixture fixture, int homeGoals, int awayGoals) {
        this.fixture = fixture;
        updateScore(homeGoals, awayGoals);
    }

    /** Rebuilds a confirmed result loaded from the database. */
    public static MatchResult restore(Fixture fixture, int homeGoals, int awayGoals, LocalDateTime recordedAt) {
        MatchResult r = new MatchResult(fixture, homeGoals, awayGoals);
        r.isFinal = true;
        r.recordedAt = recordedAt;
        return r;
    }

    /** UC-07 extension 4a: negative or missing values are rejected. */
    final void updateScore(int home, int away) {
        if (isFinal) {
            throw new IllegalStateException("A confirmed result cannot be edited.");
        }
        if (home < 0 || away < 0) {
            throw new IllegalArgumentException("Goals cannot be negative.");
        }
        if (home > MAX_GOALS || away > MAX_GOALS) {
            throw new IllegalArgumentException("Goals cannot exceed " + MAX_GOALS + ".");
        }
        if (countScoringEventsFor(fixture.getHomeClub()) > home
                || countScoringEventsFor(fixture.getAwayClub()) > away) {
            throw new IllegalArgumentException("The score is lower than the goals already logged as events.");
        }
        this.homeGoals = home;
        this.awayGoals = away;
    }

    /** UC-07 step 3.1: logs a key match event for a player in either squad. */
    public MatchEvent addEvent(int minute, EventType eventType, Player player) {
        if (isFinal) {
            throw new IllegalStateException("Events cannot be added to a confirmed result.");
        }
        if (minute < 1 || minute > 120) {
            throw new IllegalArgumentException("Minute must be between 1 and 120.");
        }
        if (eventType == null) {
            throw new IllegalArgumentException("Select an event type.");
        }
        if (player == null || !fixture.involves(player.getClub())) {
            throw new IllegalArgumentException("The player is not in either squad for this fixture.");
        }
        if (player.isSuspendedFor(fixture.getMatchday())) {
            throw new IllegalArgumentException(player.getName() + " is suspended for matchday " + fixture.getMatchday() + ".");
        }
        // An own goal counts for the other side.
        Club credited = eventType == EventType.OWN_GOAL ? fixture.getOpponentOf(player.getClub()) : player.getClub();
        if (eventType.isScoring()) {
            int allowed = credited == fixture.getHomeClub() ? homeGoals : awayGoals;
            if (countScoringEventsFor(credited) + 1 > allowed) {
                throw new IllegalArgumentException("That would be more goals for " + credited.getName()
                        + " than the entered score (" + allowed + ").");
            }
        }
        MatchEvent event = new MatchEvent(minute, eventType, describe(eventType, player), player, credited);
        events.add(event);
        events.sort((a, b) -> Integer.compare(a.getMinute(), b.getMinute()));
        return event;
    }

    /** Used when loading a confirmed result from the database. */
    public void restoreEvent(MatchEvent event) {
        events.add(event);
    }

    public void removeEvent(MatchEvent event) {
        if (isFinal) {
            throw new IllegalStateException("Events of a confirmed result cannot be removed.");
        }
        events.remove(event);
    }

    /** UC-07 step 5.1: the official confirms the result. */
    public void finalise() {
        if (isFinal) {
            throw new IllegalStateException("This result is already final.");
        }
        isFinal = true;
        recordedAt = LocalDateTime.now();
    }

    /** Undoes finalise() when the database refused to save the result. */
    public void revertFinalisation() {
        isFinal = false;
        recordedAt = null;
    }

    private int countScoringEventsFor(Club club) {
        int n = 0;
        for (MatchEvent e : events) {
            if (e.getEventType().isScoring() && e.getCreditedClub() == club) {
                n++;
            }
        }
        return n;
    }

    private static String describe(EventType type, Player p) {
        return switch (type) {
            case GOAL -> "Goal - " + p.getName();
            case PENALTY_GOAL -> "Penalty goal - " + p.getName();
            case OWN_GOAL -> "Own goal - " + p.getName();
            case SUBSTITUTION -> "Substitution - " + p.getName();
        };
    }

    public boolean isHomeWin() { return homeGoals > awayGoals; }
    public boolean isAwayWin() { return awayGoals > homeGoals; }
    public boolean isDraw() { return homeGoals == awayGoals; }

    public Fixture getFixture() { return fixture; }
    public int getHomeGoals() { return homeGoals; }
    public int getAwayGoals() { return awayGoals; }
    public boolean isFinal() { return isFinal; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public List<MatchEvent> getEvents() { return Collections.unmodifiableList(events); }
}
