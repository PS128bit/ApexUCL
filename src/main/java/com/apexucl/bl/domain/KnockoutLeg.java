package com.apexucl.bl.domain;

import java.time.LocalDateTime;

/** One match of a knockout tie. Leg 2 of a two-legged tie is hosted by the seeded club. */
public class KnockoutLeg {

    private final KnockoutTie tie;
    private final int legNumber;
    private final boolean seededHosts;
    private LocalDateTime kickOff;
    private int homeGoals;
    private int awayGoals;
    private boolean played;

    public KnockoutLeg(KnockoutTie tie, int legNumber, boolean seededHosts, LocalDateTime kickOff) {
        this.tie = tie;
        this.legNumber = legNumber;
        this.seededHosts = seededHosts;
        this.kickOff = kickOff;
    }

    void record(int home, int away) {
        if (home < 0 || away < 0) {
            throw new IllegalArgumentException("Goals cannot be negative.");
        }
        if (home > MatchResult.MAX_GOALS || away > MatchResult.MAX_GOALS) {
            throw new IllegalArgumentException("Goals cannot exceed " + MatchResult.MAX_GOALS + ".");
        }
        this.homeGoals = home;
        this.awayGoals = away;
        this.played = true;
    }

    /** Used when loading a played leg from the database. */
    public void restore(int home, int away, boolean wasPlayed) {
        this.homeGoals = home;
        this.awayGoals = away;
        this.played = wasPlayed;
    }

    public Club getHomeClub() {
        return seededHosts ? tie.getSeededClub() : tie.getUnseededClub();
    }

    public Club getAwayClub() {
        return seededHosts ? tie.getUnseededClub() : tie.getSeededClub();
    }

    /** Goals scored in this leg by the seeded club. */
    public int seededGoals() {
        return seededHosts ? homeGoals : awayGoals;
    }

    /** Goals scored in this leg by the unseeded club. */
    public int unseededGoals() {
        return seededHosts ? awayGoals : homeGoals;
    }

    public void setKickOff(LocalDateTime kickOff) { this.kickOff = kickOff; }

    public KnockoutTie getTie() { return tie; }
    public int getLegNumber() { return legNumber; }
    public boolean isSeededHosts() { return seededHosts; }
    public LocalDateTime getKickOff() { return kickOff; }
    public int getHomeGoals() { return homeGoals; }
    public int getAwayGoals() { return awayGoals; }
    public boolean isPlayed() { return played; }
}
