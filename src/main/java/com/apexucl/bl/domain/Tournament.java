package com.apexucl.bl.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The UEFA Champions League season being run.
 *
 * Creator: the tournament aggregates the 36 clubs and creates the clubs, the
 * seeding pots, the fixture schedule and the knockout bracket.
 */
public class Tournament {

    public static final int NUMBER_OF_CLUBS = 36;
    public static final int NUMBER_OF_POTS = 4;

    private final String tournamentId;
    private final String season;
    private final String format;
    private final int numberOfClubs;
    private TournamentStage currentStage;

    private final List<Club> clubs = new ArrayList<>();
    private final List<SeedingPot> pots = new ArrayList<>();
    private final List<String> seedingNotes = new ArrayList<>();
    private FixtureSchedule schedule;      // 0..1
    private LeagueTable leagueTable;       // 1
    private final List<KnockoutTie> playoffTies = new ArrayList<>();
    private Bracket bracket;               // 0..1

    public Tournament(String tournamentId, String season, String format, TournamentStage stage) {
        this.tournamentId = tournamentId;
        this.season = season;
        this.format = format;
        this.numberOfClubs = NUMBER_OF_CLUBS;
        this.currentStage = stage == null ? TournamentStage.REGISTRATION : stage;
    }

    // ---- UC-02 club registration --------------------------------------------------------------

    /** UC-02 step 7 (D5 signature): registers a club with a generated ID. */
    public Club registerClub(String name, NationalAssociation association, double coefficient) {
        return registerClub(nextClubId(name), name, association, coefficient);
    }

    /** Registers a club with a known ID (sample data and database load use this). */
    public Club registerClub(String clubId, String name, NationalAssociation association, double coefficient) {
        requireRegistrationOpen();
        Club existing = findClubByName(name);
        if (existing != null) {
            throw new DuplicateClubException(existing); // extension 7a
        }
        if (clubs.size() >= numberOfClubs) {
            throw new IllegalStateException("Registration is limited to " + numberOfClubs + " qualified clubs.");
        }
        Club club = new Club(clubId, name, association, coefficient, LocalDate.now());
        clubs.add(club);
        return club;
    }

    /** Adds a club loaded from the database without the registration checks. */
    public void restoreClub(Club club) {
        clubs.add(club);
    }

    public void removeClub(Club club) {
        requireRegistrationOpen();
        clubs.remove(club);
    }

    /** Only one club can hold the title (it is placed in Pot 1, slot 1). */
    public void markTitleHolder(Club club, boolean holder) {
        if (holder) {
            for (Club c : clubs) {
                c.setTitleHolder(false);
            }
        }
        club.setTitleHolder(holder);
    }

    public void requireRegistrationOpen() {
        if (arePotsLocked()) {
            throw new IllegalStateException("The seeding pots are locked, so the club list can no longer change.");
        }
    }

    /** Builds an ID such as "ARS" from the club name, adding a digit if it is taken. */
    public String nextClubId(String name) {
        String letters = name == null ? "" : name.replaceAll("[^A-Za-z]", "").toUpperCase();
        String base = letters.length() >= 3 ? letters.substring(0, 3) : (letters + "CLB").substring(0, 3);
        String id = base;
        int n = 2;
        while (findClub(id) != null) {
            id = base + n++;
        }
        return id;
    }

    // ---- UC-03 seeding pots --------------------------------------------------------------------

    /**
     * UC-03 steps 2-4: sorts the 36 clubs by coefficient (title holder first, extension 4a)
     * and splits them into four pots of nine. A tie on the coefficient across a pot
     * boundary is settled by an automated draw and noted (extension 3a).
     */
    public List<SeedingPot> createSeedingPots(Random draw) {
        if (arePotsLocked()) {
            throw new IllegalStateException("The pots are already locked.");
        }
        if (clubs.size() != numberOfClubs) {
            throw new IllegalStateException("Exactly " + numberOfClubs + " clubs must be registered (currently "
                    + clubs.size() + ").");
        }
        List<Club> sorted = new ArrayList<>(clubs);
        Collections.shuffle(sorted, draw); // the draw order only matters between clubs with equal coefficients
        sorted.sort(Comparator.comparing(Club::isTitleHolder).reversed()
                .thenComparing(Comparator.comparingDouble(Club::getCoefficient).reversed()));

        seedingNotes.clear();
        for (int boundary = SeedingPot.CAPACITY; boundary < numberOfClubs; boundary += SeedingPot.CAPACITY) {
            Club last = sorted.get(boundary - 1);
            Club first = sorted.get(boundary);
            if (!last.isTitleHolder() && last.getCoefficient() == first.getCoefficient()) {
                seedingNotes.add(String.format("Coefficient tie at the Pot %d/%d boundary (%s and %s, %.3f) "
                        + "settled by automated draw.", boundary / 9, boundary / 9 + 1,
                        last.getName(), first.getName(), last.getCoefficient()));
            }
        }

        pots.clear();
        for (int p = 1; p <= NUMBER_OF_POTS; p++) {
            pots.add(new SeedingPot(p));
        }
        for (int i = 0; i < sorted.size(); i++) {
            pots.get(i / SeedingPot.CAPACITY).addClub(sorted.get(i));
        }
        return Collections.unmodifiableList(pots);
    }

    public List<SeedingPot> createSeedingPots() {
        return createSeedingPots(new Random());
    }

    public void restorePots(List<SeedingPot> loaded) {
        pots.clear();
        pots.addAll(loaded);
    }

    public boolean arePotsLocked() {
        if (pots.size() != NUMBER_OF_POTS) {
            return false;
        }
        for (SeedingPot p : pots) {
            if (!p.isLocked()) {
                return false;
            }
        }
        return true;
    }

    // ---- UC-04 schedule ---------------------------------------------------------------------------

    /** UC-04 step 1.1: starts a new draft schedule. */
    public FixtureSchedule createSchedule() {
        if (!arePotsLocked()) {
            throw new IllegalStateException("Lock the seeding pots before generating fixtures.");
        }
        if (schedule != null && schedule.isApproved()) {
            throw new IllegalStateException("The schedule has already been approved.");
        }
        for (Club c : clubs) {
            c.clearFixtures();
        }
        schedule = new FixtureSchedule("SCH-" + System.currentTimeMillis(), LocalDateTime.now(), false);
        return schedule;
    }

    public void restoreSchedule(FixtureSchedule loaded) {
        this.schedule = loaded;
    }

    /** Throws away an unapproved draft. */
    public void discardDraftSchedule() {
        if (schedule != null && !schedule.isApproved()) {
            for (Club c : clubs) {
                c.clearFixtures();
            }
            schedule = null;
        }
    }

    // ---- UC-11 / UC-12 knockout ---------------------------------------------------------------------

    /** UC-11 step 2.1: keeps a confirmed play-off tie. */
    public void addTie(KnockoutTie tie) {
        playoffTies.add(tie);
    }

    public void clearPlayoffTies() {
        playoffTies.clear();
    }

    /** UC-12 step 1.4: starts the Round of 16 bracket. */
    public Bracket createBracket() {
        if (bracket != null && bracket.isLocked()) {
            throw new IllegalStateException("The bracket is already locked.");
        }
        bracket = new Bracket("BRK-" + season.replace("/", ""), LocalDateTime.now(), false);
        return bracket;
    }

    public void restoreBracket(Bracket loaded) {
        this.bracket = loaded;
    }

    public void discardDraftBracket() {
        if (bracket != null && !bracket.isLocked()) {
            bracket = null;
        }
    }

    // ---- lookups ------------------------------------------------------------------------------------

    public Club findClub(String clubId) {
        for (Club c : clubs) {
            if (c.getClubId().equalsIgnoreCase(clubId)) {
                return c;
            }
        }
        return null;
    }

    public Club findClubByName(String name) {
        if (name == null) {
            return null;
        }
        for (Club c : clubs) {
            if (c.getName().equalsIgnoreCase(name.trim())) {
                return c;
            }
        }
        return null;
    }

    public Player findPlayer(String playerId) {
        for (Club c : clubs) {
            Player p = c.getPlayer(playerId);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    public KnockoutTie findTie(String tieId) {
        for (KnockoutTie t : playoffTies) {
            if (t.getTieId().equals(tieId)) {
                return t;
            }
        }
        if (bracket != null) {
            for (KnockoutTie t : bracket.getSlots().values()) {
                if (t.getTieId().equals(tieId)) {
                    return t;
                }
            }
        }
        return null;
    }

    public void advanceTo(TournamentStage stage) {
        if (stage.ordinal() > currentStage.ordinal()) {
            currentStage = stage;
        }
    }

    public void setLeagueTable(LeagueTable table) {
        this.leagueTable = table;
    }

    public String getTournamentId() { return tournamentId; }
    public String getSeason() { return season; }
    public String getFormat() { return format; }
    public int getNumberOfClubs() { return numberOfClubs; }
    public TournamentStage getCurrentStage() { return currentStage; }
    public List<Club> getClubs() { return Collections.unmodifiableList(clubs); }
    public List<SeedingPot> getPots() { return Collections.unmodifiableList(pots); }
    public List<String> getSeedingNotes() { return Collections.unmodifiableList(seedingNotes); }
    public FixtureSchedule getSchedule() { return schedule; }
    public LeagueTable getLeagueTable() { return leagueTable; }
    public List<KnockoutTie> getPlayoffTies() { return Collections.unmodifiableList(playoffTies); }
    public Bracket getBracket() { return bracket; }
}
