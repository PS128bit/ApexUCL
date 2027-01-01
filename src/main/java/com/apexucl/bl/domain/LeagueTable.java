package com.apexucl.bl.domain;

import com.apexucl.bl.service.MatchResultObserver;
import com.apexucl.bl.service.RankingStrategy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The single 36-team league phase table (UC-08, UC-10).
 *
 * Observer (GoF): the table listens for confirmed results and updates itself, so
 * the matchday console never calls it directly. Strategy (GoF): the ordering is
 * delegated to a RankingStrategy. Information Expert: it knows its entries and tiers.
 */
public class LeagueTable implements MatchResultObserver {

    private final List<StandingEntry> entries = new ArrayList<>();
    private final List<TieBreakerRule> rules = new ArrayList<>();
    private RankingStrategy rankingStrategy;
    private LocalDateTime lastUpdated;
    private boolean isFinal;

    public LeagueTable(RankingStrategy rankingStrategy, List<TieBreakerRule> rules) {
        this.rankingStrategy = rankingStrategy;
        if (rules != null) {
            this.rules.addAll(rules);
            Collections.sort(this.rules);
        }
    }

    /** Creates one entry per registered club. */
    public void initialise(List<Club> clubs) {
        entries.clear();
        for (Club c : clubs) {
            entries.add(new StandingEntry(c));
        }
        isFinal = false;
        sort(rankingStrategy);
    }

    /** UC-07 step 5.4.1 / UC-08: a confirmed result arrives from the publisher. */
    @Override
    public void onResultConfirmed(MatchResult result) {
        applyResult(result);
        sort(rankingStrategy);
    }

    /** UC-08 step 1.1: updates both clubs' rows. */
    public void applyResult(MatchResult result) {
        if (!result.isFinal()) {
            throw new IllegalArgumentException("Only confirmed results update the table.");
        }
        if (isFinal) {
            throw new IllegalStateException("The league phase table is final.");
        }
        Fixture f = result.getFixture();
        StandingEntry home = getEntry(f.getHomeClub());
        StandingEntry away = getEntry(f.getAwayClub());
        if (home == null || away == null) {
            throw new IllegalStateException("Both clubs must be in the league table.");
        }
        home.update(result.getHomeGoals(), result.getAwayGoals(), false);
        away.update(result.getAwayGoals(), result.getHomeGoals(), true);
        lastUpdated = LocalDateTime.now();
    }

    /** UC-08 step 1.2: ranks the entries with the given strategy. */
    public void sort(RankingStrategy strategy) {
        if (strategy != null) {
            strategy.rank(entries);
        }
    }

    /** Clears every row before a full recalculation. */
    public void resetStatistics() {
        for (StandingEntry e : entries) {
            e.reset();
        }
        isFinal = false;
    }

    /** UC-10: assigns DIRECT_R16 (1-8), KNOCKOUT_PLAYOFF (9-24) and ELIMINATED (25-36). */
    public void partitionTiers() {
        for (StandingEntry e : entries) {
            e.setTier(QualificationTier.forRank(e.getRank()));
        }
        isFinal = true;
        lastUpdated = LocalDateTime.now();
    }

    /** Rows whose rank is between from and to (inclusive), in rank order. */
    public List<StandingEntry> getEntriesByRank(int from, int to) {
        List<StandingEntry> result = new ArrayList<>();
        for (StandingEntry e : getEntries()) {
            if (e.getRank() >= from && e.getRank() <= to) {
                result.add(e);
            }
        }
        return result;
    }

    public StandingEntry getEntry(Club club) {
        for (StandingEntry e : entries) {
            if (e.getClub() == club) {
                return e;
            }
        }
        return null;
    }

    /** Adds a saved row when loading from the database. */
    public void restoreEntry(StandingEntry entry) {
        entries.add(entry);
    }

    public void restoreFinal(boolean value) {
        this.isFinal = value;
    }

    public void setRankingStrategy(RankingStrategy strategy) {
        this.rankingStrategy = strategy;
    }

    /** Entries in rank order. */
    public List<StandingEntry> getEntries() {
        List<StandingEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparingInt(StandingEntry::getRank));
        return Collections.unmodifiableList(sorted);
    }

    public List<TieBreakerRule> getRules() { return Collections.unmodifiableList(rules); }
    public RankingStrategy getRankingStrategy() { return rankingStrategy; }
    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public boolean isFinal() { return isFinal; }
}
