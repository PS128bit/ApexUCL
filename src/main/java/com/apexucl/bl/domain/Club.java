package com.apexucl.bl.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One of the 36 league phase clubs.
 *
 * Information Expert: a club knows its own coefficient, association, squad and
 * fixtures, so it answers "is there a match within 48 hours?" (UC-06) itself.
 */
public class Club {

    private final String clubId;
    private String name;
    private double coefficient;
    private boolean isTitleHolder;
    private final LocalDate registeredOn;
    private NationalAssociation association;
    private Venue homeVenue;
    private int potNumber; // 0 until the pots are generated

    private final List<Player> squad = new ArrayList<>();
    private final List<Fixture> fixtures = new ArrayList<>();

    public Club(String clubId, String name, NationalAssociation association,
                double coefficient, LocalDate registeredOn) {
        if (clubId == null || clubId.isBlank()) {
            throw new IllegalArgumentException("Club ID is required.");
        }
        this.clubId = clubId;
        rename(name);
        changeAssociation(association);
        updateCoefficient(coefficient);
        this.registeredOn = registeredOn == null ? LocalDate.now() : registeredOn;
    }

    // ---- UC-02 maintenance --------------------------------------------------------

    public final void rename(String newName) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Club name is required.");
        }
        this.name = newName.trim();
    }

    public final void changeAssociation(NationalAssociation newAssociation) {
        this.association = Objects.requireNonNull(newAssociation, "Association is required.");
    }

    public final void updateCoefficient(double newCoefficient) {
        if (Double.isNaN(newCoefficient) || newCoefficient < 0 || newCoefficient > 300) {
            throw new IllegalArgumentException("Coefficient must be between 0 and 300.");
        }
        this.coefficient = newCoefficient;
    }

    public void assignHomeVenue(Venue venue) {
        this.homeVenue = venue;
    }

    public void setTitleHolder(boolean titleHolder) {
        this.isTitleHolder = titleHolder;
    }

    void assignPot(int potNumber) {
        this.potNumber = potNumber;
    }

    /** Used when loading pot allocations back from the database. */
    public void restorePot(int potNumber) {
        this.potNumber = potNumber;
    }

    // ---- squad -----------------------------------------------------------------------

    public Player addPlayer(String playerId, String playerName, int shirtNumber, String position) {
        for (Player p : squad) {
            if (p.getShirtNumber() == shirtNumber) {
                throw new IllegalArgumentException(name + " already has a player wearing #" + shirtNumber + ".");
            }
        }
        Player player = new Player(playerId, playerName, shirtNumber, position, this);
        squad.add(player);
        return player;
    }

    public void removePlayer(Player player) {
        squad.remove(player);
    }

    /** UC-09 step 2.1: returns the rostered player or null when the ID is not in this squad. */
    public Player getPlayer(String playerId) {
        for (Player p : squad) {
            if (p.getPlayerId().equals(playerId)) {
                return p;
            }
        }
        return null;
    }

    // ---- fixtures ----------------------------------------------------------------------

    void addFixture(Fixture fixture) {
        fixtures.add(fixture);
    }

    public void clearFixtures() {
        fixtures.clear();
    }

    /**
     * UC-06 step 5: true when this club already plays a match less than {@code hours}
     * before or after the given kick-off (the fixture being moved is ignored).
     */
    public boolean hasMatchWithin(LocalDateTime kickOff, int hours, Fixture ignore) {
        for (Fixture f : fixtures) {
            if (f == ignore || f.getKickOff() == null) {
                continue;
            }
            long gap = Math.abs(Duration.between(f.getKickOff(), kickOff).toHours());
            if (gap < hours) {
                return true;
            }
        }
        return false;
    }

    public boolean hasMatchWithin(LocalDateTime kickOff, int hours) {
        return hasMatchWithin(kickOff, hours, null);
    }

    /** Matchday of this club's next fixture without a result (9 once the league phase is over). */
    public int getNextMatchday() {
        int next = Integer.MAX_VALUE;
        for (Fixture f : fixtures) {
            if (f.getStatus() != FixtureStatus.COMPLETED) {
                next = Math.min(next, f.getMatchday());
            }
        }
        return next == Integer.MAX_VALUE ? 9 : next;
    }

    // ---- accessors ---------------------------------------------------------------------

    public String getClubId() { return clubId; }
    public String getName() { return name; }
    public double getCoefficient() { return coefficient; }
    public boolean isTitleHolder() { return isTitleHolder; }
    public LocalDate getRegisteredOn() { return registeredOn; }
    public NationalAssociation getAssociation() { return association; }
    public Venue getHomeVenue() { return homeVenue; }
    public int getPotNumber() { return potNumber; }
    public List<Player> getSquad() { return Collections.unmodifiableList(squad); }
    public List<Fixture> getFixtures() { return Collections.unmodifiableList(fixtures); }

    public boolean sameAssociationAs(Club other) {
        return other != null && association.equals(other.association);
    }

    @Override
    public String toString() {
        return name;
    }
}
