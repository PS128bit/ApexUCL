package com.apexucl.bl.service;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.SingleMatchTie;
import com.apexucl.bl.domain.TwoLeggedKnockoutTie;

import java.util.EnumMap;
import java.util.Map;

/**
 * The UEFA format: every round is two-legged except the Final, which is a single
 * match. The factory hides that choice from KnockoutController and also creates
 * each tie's legs with the dates from the season calendar.
 */
public class StandardTieFactory implements KnockoutTieFactory {

    private final SeasonCalendar calendar;
    private final Map<KnockoutStage, Integer> counters = new EnumMap<>(KnockoutStage.class);

    public StandardTieFactory(SeasonCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public KnockoutTie createTie(Club seeded, Club unseeded, KnockoutStage stage) {
        int n = counters.merge(stage, 1, Integer::sum);
        String id = stage.name() + "-" + n;
        KnockoutTie tie = stage == KnockoutStage.FINAL
                ? new SingleMatchTie(id, stage, seeded, unseeded)
                : new TwoLeggedKnockoutTie(id, stage, seeded, unseeded);
        tie.createLegs(calendar.knockoutKickOffs(stage, n));
        return tie;
    }

    @Override
    public void resetNumbering(KnockoutStage stage) {
        counters.remove(stage);
    }
}
