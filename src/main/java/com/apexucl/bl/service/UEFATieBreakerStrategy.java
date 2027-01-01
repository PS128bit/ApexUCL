package com.apexucl.bl.service;

import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.TieBreakerCriterion;
import com.apexucl.bl.domain.TieBreakerRule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The official UEFA order from D3 UC-08: Points, Goal Difference, Goals For,
 * Away Goals, Wins, Away Wins, then the club coefficient (extension 4a).
 * The order is data-driven: it applies whatever TieBreakerRules it is given.
 */
public class UEFATieBreakerStrategy implements RankingStrategy {

    private final List<TieBreakerRule> rules = new ArrayList<>();

    public UEFATieBreakerStrategy(List<TieBreakerRule> rules) {
        if (rules == null || rules.isEmpty()) {
            this.rules.addAll(defaultRules());
        } else {
            this.rules.addAll(rules);
        }
        this.rules.sort(Comparator.naturalOrder());
    }

    public UEFATieBreakerStrategy() {
        this(null);
    }

    /** The D3 order, used when the database has no rules yet. */
    public static List<TieBreakerRule> defaultRules() {
        List<TieBreakerRule> list = new ArrayList<>();
        int priority = 1;
        for (TieBreakerCriterion c : TieBreakerCriterion.values()) {
            list.add(new TieBreakerRule(priority++, c));
        }
        return list;
    }

    @Override
    public void rank(List<StandingEntry> entries) {
        Comparator<StandingEntry> order = (a, b) -> {
            for (TieBreakerRule rule : rules) {
                int c = rule.compare(a, b);
                if (c != 0) {
                    return c;
                }
            }
            return a.getClub().getName().compareToIgnoreCase(b.getClub().getName()); // keeps ranks distinct
        };
        entries.sort(order);
        for (int i = 0; i < entries.size(); i++) {
            entries.get(i).setRank(i + 1);
        }
    }

    @Override
    public String getName() {
        return "UEFA league phase tie-breakers";
    }

    public List<TieBreakerRule> getRules() {
        return List.copyOf(rules);
    }
}
