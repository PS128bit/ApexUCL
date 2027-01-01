package com.apexucl.bl.domain;

/** One step in the tie-breaker order, e.g. priority 2 = goal difference. Loaded from the database. */
public class TieBreakerRule implements Comparable<TieBreakerRule> {

    private final int priority;
    private final TieBreakerCriterion criterion;

    public TieBreakerRule(int priority, TieBreakerCriterion criterion) {
        if (priority < 1) {
            throw new IllegalArgumentException("Priority starts at 1.");
        }
        this.priority = priority;
        this.criterion = criterion;
    }

    public int compare(StandingEntry a, StandingEntry b) {
        return criterion.compare(a, b);
    }

    public int getPriority() { return priority; }
    public TieBreakerCriterion getCriterion() { return criterion; }

    @Override
    public int compareTo(TieBreakerRule other) {
        return Integer.compare(priority, other.priority);
    }

    @Override
    public String toString() {
        return priority + ". " + criterion.getLabel();
    }
}
