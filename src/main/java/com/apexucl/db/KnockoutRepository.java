package com.apexucl.db;

import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutLeg;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.SingleMatchTie;
import com.apexucl.bl.domain.TwoLeggedKnockoutTie;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pure Fabrication: knockout ties, their legs and the bracket (UC-11, UC-12). */
public class KnockoutRepository extends JdbcRepository {

    private static final String TWO_LEGGED = "TWO_LEGGED";
    private static final String SINGLE_MATCH = "SINGLE_MATCH";

    public KnockoutRepository(DatabaseConnection db) {
        super(db);
    }

    /** UC-11 step 2.1: stores the confirmed play-off ties (replacing any earlier ones). */
    public void savePlayoffTies(List<KnockoutTie> ties) {
        db().inTransaction("Saving the play-off pairings", c -> {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM knockout_ties WHERE knockout_stage = ?")) {
                del.setString(1, KnockoutStage.PLAYOFF.name());
                del.executeUpdate();
            }
            for (KnockoutTie t : ties) {
                writeTie(c, t, null);
            }
            return null;
        });
    }

    /** Saves one tie after a leg result. */
    public void saveTie(KnockoutTie tie, Bracket bracket) {
        db().inTransaction("Saving tie " + tie.getTieId(), c -> {
            writeTie(c, tie, bracket == null ? null : bracket.getBracketId());
            return null;
        });
    }

    /** UC-12 step 2.1: stores the bracket and all 15 of its ties in one transaction. */
    public void saveBracket(Bracket bracket) {
        db().inTransaction("Saving the knockout bracket", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO brackets (bracket_id, created_on, is_locked) VALUES (?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE is_locked = VALUES(is_locked)")) {
                ps.setString(1, bracket.getBracketId());
                setDateTime(ps, 2, bracket.getCreatedOn());
                ps.setBoolean(3, bracket.isLocked());
                ps.executeUpdate();
            }
            for (KnockoutTie t : bracket.getSlots().values()) {
                writeTie(c, t, bracket.getBracketId());
            }
            return null;
        });
    }

    private static void writeTie(Connection c, KnockoutTie t, String bracketId) throws SQLException {
        Club winner = t.getAggregateWinner();
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO knockout_ties (tie_id, knockout_stage, tie_format, seeded_club_id, unseeded_club_id, "
                        + "seeded_aggregate, unseeded_aggregate, winner_club_id, decided_by, bracket_id, bracket_slot, "
                        + "is_confirmed) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
                        + "seeded_club_id = VALUES(seeded_club_id), unseeded_club_id = VALUES(unseeded_club_id), "
                        + "seeded_aggregate = VALUES(seeded_aggregate), unseeded_aggregate = VALUES(unseeded_aggregate), "
                        + "winner_club_id = VALUES(winner_club_id), decided_by = VALUES(decided_by), "
                        + "bracket_id = VALUES(bracket_id), bracket_slot = VALUES(bracket_slot), "
                        + "is_confirmed = VALUES(is_confirmed)")) {
            ps.setString(1, t.getTieId());
            ps.setString(2, t.getRound().name());
            ps.setString(3, t.getLegCount() == 1 ? SINGLE_MATCH : TWO_LEGGED);
            setText(ps, 4, t.getSeededClub() == null ? null : t.getSeededClub().getClubId());
            setText(ps, 5, t.getUnseededClub() == null ? null : t.getUnseededClub().getClubId());
            ps.setInt(6, t.getSeededAggregate());
            ps.setInt(7, t.getUnseededAggregate());
            setText(ps, 8, winner == null ? null : winner.getClubId());
            setText(ps, 9, t.getDecidedBy());
            setText(ps, 10, bracketId);
            setInteger(ps, 11, t.getBracketSlot() == 0 ? null : t.getBracketSlot());
            ps.setBoolean(12, t.isConfirmed());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO knockout_legs (tie_id, leg_number, seeded_hosts, kick_off, home_goals, away_goals, is_played) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE kick_off = VALUES(kick_off), "
                        + "home_goals = VALUES(home_goals), away_goals = VALUES(away_goals), is_played = VALUES(is_played)")) {
            for (KnockoutLeg leg : t.getLegs()) {
                ps.setString(1, t.getTieId());
                ps.setInt(2, leg.getLegNumber());
                ps.setBoolean(3, leg.isSeededHosts());
                setDateTime(ps, 4, leg.getKickOff());
                setInteger(ps, 5, leg.isPlayed() ? leg.getHomeGoals() : null);
                setInteger(ps, 6, leg.isPlayed() ? leg.getAwayGoals() : null);
                ps.setBoolean(7, leg.isPlayed());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<KnockoutTie> loadPlayoffTies(Map<String, Club> clubsById) {
        return loadTies("knockout_stage = 'PLAYOFF'", null, clubsById);
    }

    /** Rebuilds the bracket with its ties, or returns null when none was saved. */
    public Bracket loadBracket(Map<String, Club> clubsById) {
        Bracket bracket = db().query("Loading the bracket", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT bracket_id, created_on, is_locked FROM brackets ORDER BY created_on DESC");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Bracket(rs.getString(1), getDateTime(rs, "created_on"), rs.getBoolean(3)) : null;
            }
        });
        if (bracket == null) {
            return null;
        }
        for (KnockoutTie t : loadTies("bracket_id = ?", bracket.getBracketId(), clubsById)) {
            bracket.restoreTie(t.getBracketSlot(), t);
        }
        return bracket;
    }

    private List<KnockoutTie> loadTies(String where, String param, Map<String, Club> clubsById) {
        List<KnockoutTie> ties = new ArrayList<>();
        db().query("Loading knockout ties", c -> {
            List<String[]> decisions = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT tie_id, knockout_stage, tie_format, seeded_club_id, unseeded_club_id, winner_club_id, "
                            + "decided_by, bracket_slot, is_confirmed FROM knockout_ties WHERE " + where
                            + " ORDER BY bracket_slot, tie_id")) {
                if (param != null) {
                    ps.setString(1, param);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String id = rs.getString("tie_id");
                        KnockoutStage stage = KnockoutStage.valueOf(rs.getString("knockout_stage"));
                        Club seeded = clubsById.get(rs.getString("seeded_club_id"));
                        Club unseeded = clubsById.get(rs.getString("unseeded_club_id"));
                        // The stored format decides which subclass is rebuilt (persistence boundary only).
                        KnockoutTie t = SINGLE_MATCH.equals(rs.getString("tie_format"))
                                ? new SingleMatchTie(id, stage, seeded, unseeded)
                                : new TwoLeggedKnockoutTie(id, stage, seeded, unseeded);
                        Integer slot = getNullableInt(rs, "bracket_slot");
                        t.setBracketSlot(slot == null ? 0 : slot);
                        if (rs.getBoolean("is_confirmed")) {
                            t.confirm();
                        }
                        ties.add(t);
                        decisions.add(new String[]{rs.getString("decided_by"), rs.getString("winner_club_id")});
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT leg_number, seeded_hosts, kick_off, home_goals, away_goals, is_played FROM knockout_legs "
                            + "WHERE tie_id = ? ORDER BY leg_number")) {
                for (int i = 0; i < ties.size(); i++) {
                    KnockoutTie t = ties.get(i);
                    ps.setString(1, t.getTieId());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            KnockoutLeg leg = new KnockoutLeg(t, rs.getInt("leg_number"), rs.getBoolean("seeded_hosts"),
                                    getDateTime(rs, "kick_off"));
                            Integer h = getNullableInt(rs, "home_goals");
                            Integer a = getNullableInt(rs, "away_goals");
                            leg.restore(h == null ? 0 : h, a == null ? 0 : a, rs.getBoolean("is_played"));
                            t.restoreLeg(leg);
                        }
                    }
                    t.restoreDecision(decisions.get(i)[0], clubsById.get(decisions.get(i)[1]));
                }
            }
            return null;
        });
        return ties;
    }
}
