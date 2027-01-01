package com.apexucl.db;

import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.TournamentStage;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

/** Pure Fabrication: the tournaments row (season and stage) and the demo reset. */
public class TournamentRepository extends JdbcRepository {

    /** Season tables, children first, so the reset never breaks a foreign key. */
    private static final String[] SEASON_TABLES = {
            "knockout_legs", "knockout_ties", "brackets", "standing_entries", "constraint_violations",
            "validation_reports", "suspensions", "disciplinary_records", "match_events", "match_results",
            "fixtures", "fixture_schedules", "players", "clubs", "venues"
    };

    public TournamentRepository(DatabaseConnection db) {
        super(db);
    }

    public Tournament load() {
        return db().query("Loading the tournament", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT tournament_id, season, format, current_stage FROM tournaments ORDER BY tournament_id");
                 ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new DataAccessException("The tournaments table is empty - re-run db/seed.sql.");
                }
                return new Tournament(rs.getString(1), rs.getString(2), rs.getString(3),
                        TournamentStage.valueOf(rs.getString(4)));
            }
        });
    }

    public void saveStage(Tournament t) {
        db().inTransaction("Saving the tournament stage", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE tournaments SET current_stage = ? WHERE tournament_id = ?")) {
                ps.setString(1, t.getCurrentStage().name());
                ps.setString(2, t.getTournamentId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Demo tools: deletes every season record but keeps users, associations and rules. */
    public void resetSeason(Tournament t) {
        db().inTransaction("Resetting the season", c -> {
            try (Statement st = c.createStatement()) {
                for (String table : SEASON_TABLES) {
                    st.executeUpdate("DELETE FROM " + table);
                }
                st.executeUpdate("UPDATE seeding_pots SET is_locked = 0");
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE tournaments SET current_stage = ? WHERE tournament_id = ?")) {
                ps.setString(1, TournamentStage.REGISTRATION.name());
                ps.setString(2, t.getTournamentId());
                ps.executeUpdate();
            }
            return null;
        });
    }
}
