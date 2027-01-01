package com.apexucl.bl.domain;

/** Where the tournament currently is in its life cycle (D5 enumeration). */
public enum TournamentStage {
    REGISTRATION,
    LEAGUE_PHASE,
    PLAYOFF,
    ROUND_OF_16,
    QUARTER_FINAL,
    SEMI_FINAL,
    FINAL
}
