package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.List;

/** A one-match tie, used for the Final at a neutral venue. Decided on the day, then extra time / penalties. */
public class SingleMatchTie extends KnockoutTie {

    public SingleMatchTie(String tieId, KnockoutStage round, Club seeded, Club unseeded) {
        super(tieId, round, seeded, unseeded);
    }

    @Override
    public void createLegs(List<LocalDateTime> kickOffs) {
        LocalDateTime kickOff = kickOffs != null && !kickOffs.isEmpty() ? kickOffs.get(0) : null;
        setLegs(new KnockoutLeg(this, 1, true, kickOff));
    }

    @Override
    public Club getAggregateWinner() {
        return winnerOnGoals();
    }

    @Override
    public int getLegCount() {
        return 1;
    }

    @Override
    public String getFormatLabel() {
        return "Single match (neutral venue)";
    }
}
