package com.apexucl.bl.controller;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.DuplicateClubException;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.NationalAssociation;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.SeedingPot;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.Venue;
import com.apexucl.bl.service.CoefficientService;
import com.apexucl.db.ClubRepository;
import com.apexucl.db.PlayerRepository;
import com.apexucl.db.StandingsRepository;

import java.util.List;
import java.util.Random;

/**
 * Controller (GRASP, High Cohesion: club set-up only) for
 * UC-02 Manage Club Registrations & Coefficients and UC-03 Assign Clubs to Seeding Pots.
 */
public class ClubController {

    private final Tournament tournament;
    private final CoefficientService coeffService;
    private final ClubRepository clubRepo;
    private final PlayerRepository playerRepo;
    private final StandingsRepository standingsRepo;
    private final Random draw = new Random();

    // registration in progress (UC-02 steps 3-7)
    private String pendingName;
    private String pendingCountry;
    private Double pendingCoefficient;
    private String pendingStadium;
    private String pendingCity;
    private int pendingCapacity;
    private boolean pendingTitleHolder;

    public ClubController(Tournament tournament, CoefficientService coeffService, ClubRepository clubRepo,
                          PlayerRepository playerRepo, StandingsRepository standingsRepo) {
        this.tournament = tournament;
        this.coeffService = coeffService;
        this.clubRepo = clubRepo;
        this.playerRepo = playerRepo;
        this.standingsRepo = standingsRepo;
    }

    // ---- UC-02 ----------------------------------------------------------------------------------------

    /** UC-02 step 1: opens a fresh registration form. */
    public void openClubRegistration() {
        tournament.requireRegistrationOpen();
        pendingName = null;
        pendingCountry = null;
        pendingCoefficient = null;
        pendingStadium = null;
        pendingCity = null;
        pendingCapacity = 0;
        pendingTitleHolder = false;
    }

    /** UC-02 steps 3-5: asks the UEFA coefficient service (extension 4a when it has no answer). */
    public double fetchCoefficient(String name, String countryCode) {
        requireNameAndAssociation(name, countryCode);
        double coeff = coeffService.getCoefficient(name, countryCode);       // 2.1
        pendingName = name.trim();
        pendingCountry = countryCode;
        pendingCoefficient = coeff;
        return coeff;
    }

    /** UC-02 extension 4a: the Admin types the coefficient instead. */
    public void enterCoefficientManually(String name, String countryCode, double coefficient) {
        requireNameAndAssociation(name, countryCode);
        if (Double.isNaN(coefficient) || coefficient < 0 || coefficient > 300) {
            throw new IllegalArgumentException("Coefficient must be between 0 and 300.");
        }
        pendingName = name.trim();
        pendingCountry = countryCode;
        pendingCoefficient = coefficient;
    }

    /** Home stadium and title-holder flag entered on the same form. */
    public void setPendingDetails(String stadium, String city, int capacity, boolean titleHolder) {
        if (stadium == null || stadium.isBlank()) {
            throw new IllegalArgumentException("Enter the home stadium.");
        }
        if (city == null || city.isBlank()) {
            throw new IllegalArgumentException("Enter the stadium's city.");
        }
        if (capacity < 1000 || capacity > 150_000) {
            throw new IllegalArgumentException("Stadium capacity must be between 1,000 and 150,000.");
        }
        pendingStadium = stadium.trim();
        pendingCity = city.trim();
        pendingCapacity = capacity;
        pendingTitleHolder = titleHolder;
    }

    /** UC-02 steps 6-7: commits the club and returns the number of registered clubs. */
    public int confirmClubEntry() {
        requirePending();
        NationalAssociation na = clubRepo.findAssociation(pendingCountry);    // 3.1
        Club c = tournament.registerClub(pendingName, na, pendingCoefficient); // 3.2 (extension 7a may throw)
        try {
            applyPendingVenue(c);
            tournament.markTitleHolder(c, pendingTitleHolder);
            clubRepo.save(c);                                                   // 3.3
        } catch (RuntimeException e) {
            tournament.removeClub(c); // keep memory and database in step
            throw e;
        }
        return tournament.getClubs().size();
    }

    /** UC-02 extension 7a: the Admin chooses to update the club that is already registered. */
    public int updateExistingClub() {
        requirePending();
        Club existing = tournament.findClubByName(pendingName);
        if (existing == null) {
            throw new IllegalStateException(pendingName + " is not registered yet.");
        }
        existing.updateCoefficient(pendingCoefficient);
        existing.changeAssociation(clubRepo.findAssociation(pendingCountry));
        applyPendingVenue(existing);
        tournament.markTitleHolder(existing, pendingTitleHolder);
        clubRepo.save(existing);
        return tournament.getClubs().size();
    }

    /** Edits a registered club (before the pots are locked). */
    public void updateClub(String clubId, String name, String countryCode, double coefficient,
                           String stadium, String city, int capacity, boolean titleHolder) {
        tournament.requireRegistrationOpen();
        Club club = requireClub(clubId);
        Club sameName = tournament.findClubByName(name);
        if (sameName != null && sameName != club) {
            throw new DuplicateClubException(sameName);
        }
        requireNameAndAssociation(name, countryCode);
        setPendingDetails(stadium, city, capacity, titleHolder);
        club.rename(name);
        club.changeAssociation(clubRepo.findAssociation(countryCode));
        club.updateCoefficient(coefficient);
        applyPendingVenue(club);
        tournament.markTitleHolder(club, titleHolder);
        clubRepo.save(club);
    }

    public void deleteClub(String clubId) {
        Club club = requireClub(clubId);
        tournament.removeClub(club);
        try {
            clubRepo.delete(club);
        } catch (RuntimeException e) {
            tournament.restoreClub(club);
            throw e;
        }
    }

    // ---- squads ----------------------------------------------------------------------------------------

    public Player addPlayer(String clubId, String name, int shirtNumber, String position) {
        Club club = requireClub(clubId);
        String id = nextPlayerId(club);
        Player p = club.addPlayer(id, name, shirtNumber, position);
        try {
            playerRepo.save(p);
        } catch (RuntimeException e) {
            club.removePlayer(p);
            throw e;
        }
        return p;
    }

    public void updatePlayer(String playerId, String name, int shirtNumber, String position) {
        Player p = requirePlayer(playerId);
        for (Player other : p.getClub().getSquad()) {
            if (other != p && other.getShirtNumber() == shirtNumber) {
                throw new IllegalArgumentException(p.getClub().getName() + " already has a player wearing #" + shirtNumber + ".");
            }
        }
        p.updateDetails(name, shirtNumber, position);
        playerRepo.save(p);
    }

    public void removePlayer(String playerId) {
        Player p = requirePlayer(playerId);
        playerRepo.delete(p);
        p.getClub().removePlayer(p);
    }

    private static String nextPlayerId(Club club) {
        int n = club.getSquad().size() + 1;
        String id;
        do {
            id = club.getClubId() + "-" + String.format("%02d", n++);
        } while (club.getPlayer(id) != null);
        return id;
    }

    // ---- UC-03 ----------------------------------------------------------------------------------------

    /** UC-03 steps 1-5: sorts the 36 clubs into four pots (not saved until locked). */
    public List<SeedingPot> generateSeedingPots() {
        return tournament.createSeedingPots(draw);                            // 1.1
    }

    /** UC-03 steps 6-7: locks and saves the pot allocations and opens the league table. */
    public boolean lockPotAllocations() {
        List<SeedingPot> pots = tournament.getPots();
        if (pots.size() != Tournament.NUMBER_OF_POTS) {
            throw new IllegalStateException("Generate the seeding pots first.");
        }
        for (SeedingPot p : pots) {
            p.lock();                                                         // 2.1
        }
        clubRepo.savePots(pots);
        LeagueTable table = tournament.getLeagueTable();
        table.initialise(tournament.getClubs());
        standingsRepo.saveAll(table);
        return true;
    }

    public List<String> getSeedingNotes() {
        return tournament.getSeedingNotes();
    }

    // ---- queries --------------------------------------------------------------------------------------

    public List<Club> getClubs() {
        return tournament.getClubs();
    }

    public List<NationalAssociation> getAssociations() {
        return clubRepo.findAllAssociations();
    }

    public List<SeedingPot> getPots() {
        return tournament.getPots();
    }

    public boolean arePotsLocked() {
        return tournament.arePotsLocked();
    }

    public int getRegisteredCount() {
        return tournament.getClubs().size();
    }

    public int getRemainingSlots() {
        return tournament.getNumberOfClubs() - tournament.getClubs().size();
    }

    // ---- helpers --------------------------------------------------------------------------------------

    private void applyPendingVenue(Club c) {
        if (pendingStadium == null) {
            return;
        }
        Venue current = c.getHomeVenue();
        String venueId = current != null ? current.getVenueId() : "V-" + c.getClubId();
        c.assignHomeVenue(new Venue(venueId, pendingStadium, pendingCity, pendingCapacity));
    }

    private void requireNameAndAssociation(String name, String countryCode) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Enter the club name.");
        }
        if (name.trim().length() > 80) {
            throw new IllegalArgumentException("Club name is too long (80 characters maximum).");
        }
        if (countryCode == null || clubRepo.findAssociation(countryCode) == null) {
            throw new IllegalArgumentException("Choose the club's national association.");
        }
    }

    private void requirePending() {
        if (pendingName == null || pendingCoefficient == null) {
            throw new IllegalStateException("Fetch or enter the coefficient first.");
        }
        if (pendingStadium == null) {
            throw new IllegalStateException("Enter the home stadium details.");
        }
    }

    private Club requireClub(String clubId) {
        Club club = tournament.findClub(clubId);
        if (club == null) {
            throw new IllegalArgumentException("Unknown club " + clubId + ".");
        }
        return club;
    }

    private Player requirePlayer(String playerId) {
        Player p = tournament.findPlayer(playerId);
        if (p == null) {
            throw new IllegalArgumentException("Unknown player " + playerId + ".");
        }
        return p;
    }
}
