package com.apexucl.bl.domain;

/**
 * The UEFA tie-breaking criteria, in the order of D3 UC-08 step 4.
 * Each constant overrides compare(), so the ranking strategy can apply any
 * list of rules without a switch on the criterion. Higher values rank first.
 */
public enum TieBreakerCriterion {

    POINTS("Points") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Integer.compare(b.getPoints(), a.getPoints());
        }
    },
    GOAL_DIFFERENCE("Goal difference") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Integer.compare(b.getGoalDifference(), a.getGoalDifference());
        }
    },
    GOALS_FOR("Goals scored") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Integer.compare(b.getGoalsFor(), a.getGoalsFor());
        }
    },
    AWAY_GOALS("Away goals scored") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Integer.compare(b.getAwayGoals(), a.getAwayGoals());
        }
    },
    WINS("Wins") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Integer.compare(b.getWins(), a.getWins());
        }
    },
    AWAY_WINS("Away wins") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Integer.compare(b.getAwayWins(), a.getAwayWins());
        }
    },
    CLUB_COEFFICIENT("5-year UEFA club coefficient") {
        @Override
        public int compare(StandingEntry a, StandingEntry b) {
            return Double.compare(b.getClub().getCoefficient(), a.getClub().getCoefficient());
        }
    };

    private final String label;

    TieBreakerCriterion(String label) {
        this.label = label;
    }

    public abstract int compare(StandingEntry a, StandingEntry b);

    public String getLabel() {
        return label;
    }
}
