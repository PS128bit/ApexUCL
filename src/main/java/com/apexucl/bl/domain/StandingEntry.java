package com.apexucl.bl.domain;

/**
 * One club's row in the 36-team table.
 * Information Expert: the entry updates its own points, goal difference and wins (UC-08 step 1.1.1).
 */
public class StandingEntry {

    public static final int POINTS_FOR_WIN = 3;
    public static final int POINTS_FOR_DRAW = 1;

    private final Club club;
    private int rank;
    private int played;
    private int wins;
    private int draws;
    private int losses;
    private int goalsFor;
    private int goalsAgainst;
    private int goalDifference;
    private int awayGoals;
    private int awayWins;
    private int points;
    private QualificationTier tier;

    public StandingEntry(Club club) {
        this.club = club;
    }

    /** Applies one match from this club's point of view. */
    public void update(int scored, int conceded, boolean isAway) {
        played++;
        goalsFor += scored;
        goalsAgainst += conceded;
        goalDifference = goalsFor - goalsAgainst;
        if (isAway) {
            awayGoals += scored;
        }
        if (scored > conceded) {
            wins++;
            points += POINTS_FOR_WIN;
            if (isAway) {
                awayWins++;
            }
        } else if (scored == conceded) {
            draws++;
            points += POINTS_FOR_DRAW;
        } else {
            losses++;
        }
    }

    /** Clears the statistics before a full recalculation. */
    public void reset() {
        played = wins = draws = losses = goalsFor = goalsAgainst = goalDifference = awayGoals = awayWins = points = 0;
        tier = null;
    }

    /** Restores saved statistics from the database. */
    public void restore(int rank, int played, int wins, int draws, int losses, int goalsFor,
                        int goalsAgainst, int awayGoals, int awayWins, int points, QualificationTier tier) {
        this.rank = rank;
        this.played = played;
        this.wins = wins;
        this.draws = draws;
        this.losses = losses;
        this.goalsFor = goalsFor;
        this.goalsAgainst = goalsAgainst;
        this.goalDifference = goalsFor - goalsAgainst;
        this.awayGoals = awayGoals;
        this.awayWins = awayWins;
        this.points = points;
        this.tier = tier;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public void setTier(QualificationTier tier) {
        this.tier = tier;
    }

    public Club getClub() { return club; }
    public int getRank() { return rank; }
    public int getPlayed() { return played; }
    public int getWins() { return wins; }
    public int getDraws() { return draws; }
    public int getLosses() { return losses; }
    public int getGoalsFor() { return goalsFor; }
    public int getGoalsAgainst() { return goalsAgainst; }
    public int getGoalDifference() { return goalDifference; }
    public int getAwayGoals() { return awayGoals; }
    public int getAwayWins() { return awayWins; }
    public int getPoints() { return points; }
    public QualificationTier getTier() { return tier; }
}
