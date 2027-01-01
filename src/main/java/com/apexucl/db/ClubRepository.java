package com.apexucl.db;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.NationalAssociation;
import com.apexucl.bl.domain.SeedingPot;
import com.apexucl.bl.domain.Venue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure Fabrication / Low Coupling: persistence of associations, venues, clubs and
 * pot allocations (UC-02, UC-03). Keeps an identity map so every lookup returns
 * the same in-memory object.
 */
public class ClubRepository extends JdbcRepository {

    private final Map<String, NationalAssociation> associations = new LinkedHashMap<>();
    private final Map<String, Venue> venues = new LinkedHashMap<>();
    private final Map<String, Club> clubs = new LinkedHashMap<>();

    public ClubRepository(DatabaseConnection db) {
        super(db);
    }

    // ---- associations -----------------------------------------------------------------------------

    public List<NationalAssociation> findAllAssociations() {
        if (associations.isEmpty()) {
            db().query("Loading national associations", c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT association_code, association_name FROM national_associations ORDER BY association_name");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        NationalAssociation na = new NationalAssociation(rs.getString(1), rs.getString(2));
                        associations.put(na.getCode(), na);
                    }
                }
                return null;
            });
        }
        return new ArrayList<>(associations.values());
    }

    /** UC-02 step 3.1. */
    public NationalAssociation findAssociation(String code) {
        findAllAssociations();
        return code == null ? null : associations.get(code.trim().toUpperCase());
    }

    // ---- venues -----------------------------------------------------------------------------------------

    public List<Venue> findAllVenues() {
        if (venues.isEmpty()) {
            db().query("Loading venues", c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT venue_id, stadium_name, city, capacity FROM venues ORDER BY stadium_name");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Venue v = new Venue(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4));
                        venues.put(v.getVenueId(), v);
                    }
                }
                return null;
            });
        }
        return new ArrayList<>(venues.values());
    }

    public Venue findVenue(String venueId) {
        findAllVenues();
        return venueId == null ? null : venues.get(venueId);
    }

    public void saveVenue(Venue venue) {
        db().inTransaction("Saving venue " + venue.getStadiumName(), c -> {
            upsertVenue(c, venue);
            return null;
        });
    }

    private void upsertVenue(Connection c, Venue v) throws SQLException {
        String sql = "INSERT INTO venues (venue_id, stadium_name, city, capacity) VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE stadium_name = VALUES(stadium_name), city = VALUES(city), "
                + "capacity = VALUES(capacity)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, v.getVenueId());
            ps.setString(2, v.getStadiumName());
            ps.setString(3, v.getCity());
            ps.setInt(4, v.getCapacity());
            ps.executeUpdate();
        }
        venues.put(v.getVenueId(), v);
    }

    // ---- clubs --------------------------------------------------------------------------------------------

    /** Loads every registered club (with association and home venue) into the identity map. */
    public List<Club> findAllClubs() {
        findAllAssociations();
        findAllVenues();
        clubs.clear();
        String sql = "SELECT club_id, club_name, association_code, home_venue_id, coefficient, is_title_holder, "
                + "registered_on, pot_number FROM clubs ORDER BY is_title_holder DESC, coefficient DESC, club_name";
        db().query("Loading clubs", c -> {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Club club = new Club(rs.getString("club_id"), rs.getString("club_name"),
                            associations.get(rs.getString("association_code")),
                            rs.getBigDecimal("coefficient").doubleValue(), getDate(rs, "registered_on"));
                    club.assignHomeVenue(venues.get(rs.getString("home_venue_id")));
                    club.setTitleHolder(rs.getBoolean("is_title_holder"));
                    Integer pot = getNullableInt(rs, "pot_number");
                    club.restorePot(pot == null ? 0 : pot);
                    clubs.put(club.getClubId(), club);
                }
            }
            return null;
        });
        return new ArrayList<>(clubs.values());
    }

    public Club findById(String clubId) {
        return clubs.get(clubId);
    }

    /** UC-02 step 3.3: inserts or updates a club (and its home venue) in one transaction. */
    public void save(Club club) {
        db().inTransaction("Saving club " + club.getName(), c -> {
            if (club.getHomeVenue() != null) {
                upsertVenue(c, club.getHomeVenue());
            }
            upsertClub(c, club);
            if (club.isTitleHolder()) { // only one title holder
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE clubs SET is_title_holder = 0 WHERE club_id <> ?")) {
                    ps.setString(1, club.getClubId());
                    ps.executeUpdate();
                }
            }
            return null;
        });
        clubs.put(club.getClubId(), club);
    }

    /** Saves several clubs in one transaction (sample data import). */
    public void saveAll(Collection<Club> list) {
        db().inTransaction("Saving clubs", c -> {
            for (Club club : list) {
                if (club.getHomeVenue() != null) {
                    upsertVenue(c, club.getHomeVenue());
                }
                upsertClub(c, club);
                clubs.put(club.getClubId(), club);
            }
            return null;
        });
    }

    private static void upsertClub(Connection c, Club club) throws SQLException {
        String sql = "INSERT INTO clubs (club_id, club_name, association_code, home_venue_id, coefficient, "
                + "is_title_holder, registered_on, pot_number) VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE club_name = VALUES(club_name), association_code = VALUES(association_code), "
                + "home_venue_id = VALUES(home_venue_id), coefficient = VALUES(coefficient), "
                + "is_title_holder = VALUES(is_title_holder), pot_number = VALUES(pot_number)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, club.getClubId());
            ps.setString(2, club.getName());
            ps.setString(3, club.getAssociation().getCode());
            setText(ps, 4, club.getHomeVenue() == null ? null : club.getHomeVenue().getVenueId());
            ps.setBigDecimal(5, java.math.BigDecimal.valueOf(club.getCoefficient()));
            ps.setBoolean(6, club.isTitleHolder());
            setDate(ps, 7, club.getRegisteredOn());
            setInteger(ps, 8, club.getPotNumber() == 0 ? null : club.getPotNumber());
            ps.executeUpdate();
        }
    }

    /** Deletes a club; its players and table row go with it (ON DELETE CASCADE). */
    public void delete(Club club) {
        db().inTransaction("Deleting club " + club.getName(), c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM clubs WHERE club_id = ?")) {
                ps.setString(1, club.getClubId());
                ps.executeUpdate();
            }
            return null;
        });
        clubs.remove(club.getClubId());
    }

    // ---- pots ------------------------------------------------------------------------------------------------

    /** UC-03 step 7: writes the locked pot of every club in one transaction. */
    public void savePots(List<SeedingPot> pots) {
        db().inTransaction("Saving seeding pots", c -> {
            try (PreparedStatement pot = c.prepareStatement(
                    "INSERT INTO seeding_pots (pot_number, capacity, is_locked) VALUES (?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE capacity = VALUES(capacity), is_locked = VALUES(is_locked)");
                 PreparedStatement club = c.prepareStatement("UPDATE clubs SET pot_number = ? WHERE club_id = ?")) {
                for (SeedingPot p : pots) {
                    pot.setInt(1, p.getPotNumber());
                    pot.setInt(2, p.getCapacity());
                    pot.setBoolean(3, p.isLocked());
                    pot.executeUpdate();
                    for (Club member : p.getClubs()) {
                        club.setInt(1, p.getPotNumber());
                        club.setString(2, member.getClubId());
                        club.addBatch();
                    }
                }
                club.executeBatch();
            }
            return null;
        });
    }

    /** Rebuilds the locked pots, or returns an empty list when the pots were never locked. */
    public List<SeedingPot> loadPots(List<Club> clubList) {
        List<SeedingPot> pots = new ArrayList<>();
        db().query("Loading seeding pots", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT pot_number, capacity, is_locked FROM seeding_pots ORDER BY pot_number");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    pots.add(new SeedingPot(rs.getInt(1), rs.getInt(2), rs.getBoolean(3)));
                }
            }
            return null;
        });
        boolean allLocked = pots.size() == 4 && pots.stream().allMatch(SeedingPot::isLocked);
        if (!allLocked) {
            return List.of();
        }
        for (Club club : clubList) { // clubList is already in title-holder / coefficient order
            if (club.getPotNumber() >= 1 && club.getPotNumber() <= 4) {
                pots.get(club.getPotNumber() - 1).restoreClub(club);
            }
        }
        return pots;
    }

    /** Forgets cached rows after a demo reset. */
    public void clearCache() {
        clubs.clear();
        venues.clear();
    }
}
