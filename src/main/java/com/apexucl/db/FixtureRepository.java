package com.apexucl.db;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.EventType;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.MatchEvent;
import com.apexucl.bl.domain.MatchResult;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.Venue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

/**
 * Pure Fabrication / Low Coupling: persistence of the schedule, its fixtures and
 * their results and match events (UC-04, UC-06, UC-07).
 */
public class FixtureRepository extends JdbcRepository {

    private final ClubRepository clubRepository;
    private FixtureSchedule loaded; // identity map for findById

    public FixtureRepository(DatabaseConnection db, ClubRepository clubRepository) {
        super(db);
        this.clubRepository = clubRepository;
    }

    /** UC-06 step 1.1 / UC-07 step 1.1: the fixture object currently in memory. */
    public Fixture findById(String fixtureId) {
        return loaded == null || fixtureId == null ? null : loaded.findFixture(fixtureId.trim());
    }

    /** UC-06 step 3.1. */
    public Venue findVenue(String venueId) {
        return clubRepository.findVenue(venueId);
    }

    /** UC-04 step 2.3: replaces any old schedule with the approved one in a single transaction. */
    public void saveSchedule(FixtureSchedule schedule) {
        db().inTransaction("Saving the fixture schedule", c -> {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM fixture_schedules")) {
                del.executeUpdate(); // fixtures, results, events and cards cascade
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO fixture_schedules (schedule_id, generated_on, total_fixtures, is_approved) "
                            + "VALUES (?, ?, ?, ?)")) {
                ps.setString(1, schedule.getScheduleId());
                setDateTime(ps, 2, schedule.getGeneratedOn());
                ps.setInt(3, schedule.getTotalFixtures());
                ps.setBoolean(4, schedule.isApproved());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO fixtures (fixture_id, schedule_id, matchday, home_club_id, away_club_id, venue_id, "
                            + "kick_off, fixture_status) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                for (Fixture f : schedule.getFixtures()) {
                    ps.setString(1, f.getFixtureId());
                    ps.setString(2, schedule.getScheduleId());
                    ps.setInt(3, f.getMatchday());
                    ps.setString(4, f.getHomeClub().getClubId());
                    ps.setString(5, f.getAwayClub().getClubId());
                    setText(ps, 6, f.getVenue() == null ? null : f.getVenue().getVenueId());
                    setDateTime(ps, 7, f.getKickOff());
                    ps.setString(8, f.getStatus().name());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            for (Fixture f : schedule.getFixtures()) {
                if (f.hasFinalResult()) {
                    writeResult(c, f.getResult());
                }
            }
            return null;
        });
        loaded = schedule;
    }

    /**
     * UC-06 step 3.5 / UC-07 step 5.3: saves the fixture and, if it has one, its
     * confirmed result and events - all in one JDBC transaction (COMMIT / ROLLBACK).
     */
    public void save(Fixture f) {
        db().inTransaction("Saving fixture " + f.getFixtureId(), c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE fixtures SET kick_off = ?, venue_id = ?, fixture_status = ? WHERE fixture_id = ?")) {
                setDateTime(ps, 1, f.getKickOff());
                setText(ps, 2, f.getVenue() == null ? null : f.getVenue().getVenueId());
                ps.setString(3, f.getStatus().name());
                ps.setString(4, f.getFixtureId());
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Fixture " + f.getFixtureId() + " is not in the database.");
                }
            }
            if (f.hasFinalResult()) {
                writeResult(c, f.getResult());
            }
            return null;
        });
    }

    private static void writeResult(Connection c, MatchResult r) throws SQLException {
        String fixtureId = r.getFixture().getFixtureId();
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO match_results (fixture_id, home_goals, away_goals, is_final, recorded_at) "
                        + "VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE home_goals = VALUES(home_goals), "
                        + "away_goals = VALUES(away_goals), is_final = VALUES(is_final), recorded_at = VALUES(recorded_at)")) {
            ps.setString(1, fixtureId);
            ps.setInt(2, r.getHomeGoals());
            ps.setInt(3, r.getAwayGoals());
            ps.setBoolean(4, r.isFinal());
            setDateTime(ps, 5, r.getRecordedAt() == null ? java.time.LocalDateTime.now() : r.getRecordedAt());
            ps.executeUpdate();
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM match_events WHERE fixture_id = ?")) {
            del.setString(1, fixtureId);
            del.executeUpdate();
        }
        if (r.getEvents().isEmpty()) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO match_events (fixture_id, event_minute, event_type, player_id, credited_club_id, description) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            for (MatchEvent e : r.getEvents()) {
                ps.setString(1, fixtureId);
                ps.setInt(2, e.getMinute());
                ps.setString(3, e.getEventType().name());
                setText(ps, 4, e.getPlayer() == null ? null : e.getPlayer().getPlayerId());
                ps.setString(5, e.getCreditedClub().getClubId());
                ps.setString(6, e.getDescription());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** Rebuilds the saved schedule with every fixture, result and event; null when there is none. */
    public FixtureSchedule loadSchedule(Map<String, Club> clubsById, Map<String, Player> playersById) {
        FixtureSchedule schedule = db().query("Loading the fixture schedule", c -> {
            FixtureSchedule s = null;
            boolean approved = false;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT schedule_id, generated_on, is_approved FROM fixture_schedules ORDER BY generated_on DESC");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    s = new FixtureSchedule(rs.getString("schedule_id"), getDateTime(rs, "generated_on"), false);
                    approved = rs.getBoolean("is_approved");
                }
            }
            if (s == null) {
                return null;
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT fixture_id, matchday, home_club_id, away_club_id, venue_id, kick_off, fixture_status "
                            + "FROM fixtures WHERE schedule_id = ? ORDER BY matchday, kick_off, fixture_id")) {
                ps.setString(1, s.getScheduleId());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Fixture f = s.createFixture(rs.getString("fixture_id"),
                                clubsById.get(rs.getString("home_club_id")), clubsById.get(rs.getString("away_club_id")),
                                rs.getInt("matchday"), getDateTime(rs, "kick_off"),
                                clubRepository.findVenue(rs.getString("venue_id")));
                        f.setStatus(FixtureStatus.valueOf(rs.getString("fixture_status")));
                    }
                }
            }
            s.restoreApproval(approved);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT fixture_id, home_goals, away_goals, recorded_at FROM match_results WHERE is_final = 1");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Fixture f = s.findFixture(rs.getString("fixture_id"));
                    if (f != null) {
                        f.restoreResult(MatchResult.restore(f, rs.getInt("home_goals"), rs.getInt("away_goals"),
                                getDateTime(rs, "recorded_at")));
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT fixture_id, event_minute, event_type, player_id, credited_club_id, description "
                            + "FROM match_events ORDER BY fixture_id, event_minute, event_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Fixture f = s.findFixture(rs.getString("fixture_id"));
                    if (f != null && f.getResult() != null) {
                        f.getResult().restoreEvent(new MatchEvent(rs.getInt("event_minute"),
                                EventType.valueOf(rs.getString("event_type")), rs.getString("description"),
                                playersById.get(rs.getString("player_id")),
                                clubsById.get(rs.getString("credited_club_id"))));
                    }
                }
            }
            return s;
        });
        loaded = schedule;
        return schedule;
    }

    /** Lets findById see a schedule that was just approved or imported. */
    public void register(FixtureSchedule schedule) {
        this.loaded = schedule;
    }
}
