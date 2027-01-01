package com.apexucl.bl.controller;

import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.TieBreakerRule;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.service.RankingStrategy;
import com.apexucl.db.StandingsRepository;

import java.util.List;

/**
 * Controller (GRASP) for UC-08 Recalculate Dynamic 36-Team Standings and
 * UC-10 Partition Standings into Qualification Tiers.
 */
public class StandingsController {

    private final Tournament tournament;
    private final LeagueTable leagueTable;
    private final RankingStrategy strategy;
    private final StandingsRepository standingsRepo;

    public StandingsController(Tournament tournament, LeagueTable leagueTable, RankingStrategy strategy,
                               StandingsRepository standingsRepo) {
        this.tournament = tournament;
        this.leagueTable = leagueTable;
        this.strategy = strategy;
        this.standingsRepo = standingsRepo;
    }

    /** UC-08 (Admin clicks 'Recalculate Table'): rebuilds every row from the confirmed results. */
    public List<StandingEntry> recalculateTable() {
        if (!tournament.getPlayoffTies().isEmpty()) {
            throw new IllegalStateException("The knockout phase has started; the league table is closed.");
        }
        if (leagueTable.getEntries().isEmpty()) {
            if (!tournament.arePotsLocked()) {
                throw new IllegalStateException("The table opens once the seeding pots are locked.");
            }
            leagueTable.initialise(tournament.getClubs());
        }
        leagueTable.resetStatistics();
        FixtureSchedule s = tournament.getSchedule();
        if (s != null) {
            for (Fixture f : s.getFixtures()) {
                if (f.hasFinalResult()) {
                    leagueTable.applyResult(f.getResult());                    // 1.1
                }
            }
        }
        leagueTable.sort(strategy);                                            // 1.2
        standingsRepo.saveAll(leagueTable);
        return leagueTable.getEntriesByRank(1, Tournament.NUMBER_OF_CLUBS);     // 1.3
    }

    /** UC-10: splits the final table into the three qualification tiers. */
    public LeagueTable partitionQualificationTiers() {
        FixtureSchedule s = tournament.getSchedule();
        if (s == null || !s.isLeaguePhaseComplete()) {
            int done = s == null ? 0 : s.countCompleted();
            throw new IllegalStateException("All " + FixtureSchedule.TOTAL_FIXTURES + " league phase results are needed "
                    + "first (" + done + " recorded).");
        }
        leagueTable.partitionTiers();                                          // 1.1
        standingsRepo.saveAll(leagueTable);
        return leagueTable;
    }

    public LeagueTable getTable() {
        return leagueTable;
    }

    public List<TieBreakerRule> getTieBreakerRules() {
        return leagueTable.getRules();
    }

    public String getStrategyName() {
        return strategy.getName();
    }

    public int getCompletedFixtures() {
        return tournament.getSchedule() == null ? 0 : tournament.getSchedule().countCompleted();
    }
}
