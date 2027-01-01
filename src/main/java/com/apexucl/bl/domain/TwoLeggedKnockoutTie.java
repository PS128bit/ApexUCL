package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A two-legged tie: the unseeded club hosts leg 1 and the seeded club hosts leg 2
 * (UC-11 step 4). Decided on aggregate, then extra time / penalties.
 */
public class TwoLeggedKnockoutTie extends KnockoutTie {

    public TwoLeggedKnockoutTie(String tieId, KnockoutStage round, Club seeded, Club unseeded) {
        super(tieId, round, seeded, unseeded);
    }

    @Override
    public void createLegs(List<LocalDateTime> kickOffs) {
        setLegs(new KnockoutLeg(this, 1, false, kickOffAt(kickOffs, 0)),
                new KnockoutLeg(this, 2, true, kickOffAt(kickOffs, 1)));
    }

    @Override
    public Club getAggregateWinner() {
        return winnerOnGoals();
    }

    @Override
    public int getLegCount() {
        return 2;
    }

    @Override
    public String getFormatLabel() {
        return "Two legs (seeded club at home in leg 2)";
    }

    private static LocalDateTime kickOffAt(List<LocalDateTime> kickOffs, int index) {
        return kickOffs != null && kickOffs.size() > index ? kickOffs.get(index) : null;
    }
}
