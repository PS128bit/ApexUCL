package com.apexucl.db;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.QualificationTier;
import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.TieBreakerCriterion;
import com.apexucl.bl.domain.TieBreakerRule;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pure Fabrication: the standing_entries and tie_breaker_rules tables (UC-08, UC-10). */
public class StandingsRepository extends JdbcRepository {

    public StandingsRepository(DatabaseConnection db) {
        super(db);
    }

    public List<TieBreakerRule> loadRules() {
        List<TieBreakerRule> rules = new ArrayList<>();
        db().query("Loading tie-breaker rules", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT priority, criterion FROM tie_breaker_rules ORDER BY priority");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rules.add(new TieBreakerRule(rs.getInt(1), TieBreakerCriterion.valueOf(rs.getString(2))));
                }
            }
            return null;
        });
        return rules;
    }

    /** Replaces the stored table with the current 36 rows in one transaction. */
    public void saveAll(LeagueTable table) {
        db().inTransaction("Saving the league table", c -> {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM standing_entries")) {
                del.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO standing_entries (club_id, rank_position, played, wins, draws, losses, goals_for, "
                            + "goals_against, goal_difference, away_goals, away_wins, points, qualification_tier) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                for (StandingEntry e : table.getEntries()) {
                    ps.setString(1, e.getClub().getClubId());
                    ps.setInt(2, e.getRank());
                    ps.setInt(3, e.getPlayed());
                    ps.setInt(4, e.getWins());
                    ps.setInt(5, e.getDraws());
                    ps.setInt(6, e.getLosses());
                    ps.setInt(7, e.getGoalsFor());
                    ps.setInt(8, e.getGoalsAgainst());
                    ps.setInt(9, e.getGoalDifference());
                    ps.setInt(10, e.getAwayGoals());
                    ps.setInt(11, e.getAwayWins());
                    ps.setInt(12, e.getPoints());
                    setText(ps, 13, e.getTier() == null ? null : e.getTier().name());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    /** Loads the saved rows into the table; returns how many were found. */
    public int loadInto(LeagueTable table, Map<String, Club> clubsById) {
        int[] count = {0};
        boolean[] tiered = {false};
        db().query("Loading the league table", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT club_id, rank_position, played, wins, draws, losses, goals_for, goals_against, "
                            + "away_goals, away_wins, points, qualification_tier FROM standing_entries ORDER BY rank_position");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Club club = clubsById.get(rs.getString("club_id"));
                    if (club == null) {
                        continue;
                    }
                    String tier = rs.getString("qualification_tier");
                    StandingEntry e = new StandingEntry(club);
                    e.restore(rs.getInt("rank_position"), rs.getInt("played"), rs.getInt("wins"), rs.getInt("draws"),
                            rs.getInt("losses"), rs.getInt("goals_for"), rs.getInt("goals_against"),
                            rs.getInt("away_goals"), rs.getInt("away_wins"), rs.getInt("points"),
                            tier == null ? null : QualificationTier.valueOf(tier));
                    table.restoreEntry(e);
                    tiered[0] |= tier != null;
                    count[0]++;
                }
            }
            return null;
        });
        table.restoreFinal(tiered[0]);
        return count[0];
    }
}
