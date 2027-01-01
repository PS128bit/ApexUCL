package com.apexucl.db;

import com.apexucl.bl.domain.CardType;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.DisciplinaryRecord;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.Suspension;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Pure Fabrication: squads, cards and suspensions (players, disciplinary_records, suspensions tables). */
public class PlayerRepository extends JdbcRepository {

    public PlayerRepository(DatabaseConnection db) {
        super(db);
    }

    /** Loads every squad into its club. */
    public void loadSquads(Map<String, Club> clubsById) {
        String sql = "SELECT player_id, club_id, player_name, shirt_number, playing_position FROM players "
                + "ORDER BY club_id, shirt_number";
        db().query("Loading squads", c -> {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Club club = clubsById.get(rs.getString("club_id"));
                    if (club != null) {
                        club.addPlayer(rs.getString("player_id"), rs.getString("player_name"),
                                rs.getInt("shirt_number"), rs.getString("playing_position"));
                    }
                }
            }
            return null;
        });
    }

    public void save(Player player) {
        db().inTransaction("Saving player " + player.getName(), c -> {
            upsert(c, player);
            return null;
        });
    }

    public void saveAll(Collection<Player> players) {
        db().inTransaction("Saving squads", c -> {
            for (Player p : players) {
                upsert(c, p);
            }
            return null;
        });
    }

    private static void upsert(Connection c, Player p) throws SQLException {
        String sql = "INSERT INTO players (player_id, club_id, player_name, shirt_number, playing_position, player_status) "
                + "VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE player_name = VALUES(player_name), "
                + "shirt_number = VALUES(shirt_number), playing_position = VALUES(playing_position), "
                + "player_status = VALUES(player_status)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, p.getPlayerId());
            ps.setString(2, p.getClub().getClubId());
            ps.setString(3, p.getName());
            ps.setInt(4, p.getShirtNumber());
            ps.setString(5, p.getPosition());
            ps.setString(6, p.getStatus().name());
            ps.executeUpdate();
        }
    }

    public void delete(Player player) {
        db().inTransaction("Removing player " + player.getName(), c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM players WHERE player_id = ?")) {
                ps.setString(1, player.getPlayerId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** UC-09 step 3: saves the card, any suspension it triggered and the player's status together. */
    public void saveCard(DisciplinaryRecord record, Suspension suspension) {
        db().inTransaction("Saving disciplinary record", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO disciplinary_records (record_id, player_id, fixture_id, card_type, card_minute, issued_on) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, record.getRecordId());
                ps.setString(2, record.getPlayer().getPlayerId());
                ps.setString(3, record.getFixture().getFixtureId());
                ps.setString(4, record.getCardType().name());
                ps.setInt(5, record.getMinute());
                setDate(ps, 6, record.getIssuedOn());
                ps.executeUpdate();
            }
            if (suspension != null) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO suspensions (suspension_id, player_id, record_id, reason, matches_banned, "
                                + "start_matchday, is_active) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, suspension.getSuspensionId());
                    ps.setString(2, record.getPlayer().getPlayerId());
                    ps.setString(3, record.getRecordId());
                    ps.setString(4, suspension.getReason());
                    ps.setInt(5, suspension.getMatchesBanned());
                    ps.setInt(6, suspension.getStartMatchday());
                    ps.setBoolean(7, suspension.isActive());
                    ps.executeUpdate();
                }
            }
            updateStatus(c, record.getPlayer());
            return null;
        });
    }

    /** Deletes a card entered by mistake; its suspension is removed by ON DELETE CASCADE. */
    public void deleteCard(DisciplinaryRecord record) {
        db().inTransaction("Deleting disciplinary record", c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM disciplinary_records WHERE record_id = ?")) {
                ps.setString(1, record.getRecordId());
                ps.executeUpdate();
            }
            updateStatus(c, record.getPlayer());
            return null;
        });
    }

    private static void updateStatus(Connection c, Player p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE players SET player_status = ? WHERE player_id = ?")) {
            ps.setString(1, p.getStatus().name());
            ps.setString(2, p.getPlayerId());
            ps.executeUpdate();
        }
    }

    /** Rebuilds every card and suspension after the squads and fixtures are loaded. */
    public void loadDiscipline(Map<String, Player> playersById, FixtureSchedule schedule) {
        if (schedule == null) {
            return;
        }
        Map<String, DisciplinaryRecord> records = new HashMap<>();
        db().query("Loading disciplinary records", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT record_id, player_id, fixture_id, card_type, card_minute, issued_on "
                            + "FROM disciplinary_records ORDER BY issued_on, card_minute");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Player p = playersById.get(rs.getString("player_id"));
                    Fixture f = schedule.findFixture(rs.getString("fixture_id"));
                    if (p == null || f == null) {
                        continue;
                    }
                    DisciplinaryRecord r = new DisciplinaryRecord(rs.getString("record_id"),
                            CardType.valueOf(rs.getString("card_type")), rs.getInt("card_minute"),
                            getDate(rs, "issued_on"), f, p);
                    p.restoreRecord(r);
                    records.put(r.getRecordId(), r);
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT suspension_id, player_id, record_id, reason, matches_banned, start_matchday, is_active "
                            + "FROM suspensions");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Player p = playersById.get(rs.getString("player_id"));
                    DisciplinaryRecord r = records.get(rs.getString("record_id"));
                    if (p != null && r != null) {
                        p.restoreSuspension(new Suspension(rs.getString("suspension_id"), rs.getString("reason"),
                                rs.getInt("matches_banned"), rs.getInt("start_matchday"),
                                rs.getBoolean("is_active"), r));
                    }
                }
            }
            return null;
        });
    }
}
