package com.apexucl.bl.controller;

import com.apexucl.bl.domain.CardType;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.DisciplinaryRecord;
import com.apexucl.bl.domain.EventType;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.MatchEvent;
import com.apexucl.bl.domain.MatchResult;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.PlayerStatus;
import com.apexucl.bl.domain.Suspension;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.service.MatchResultPublisher;
import com.apexucl.db.FixtureRepository;
import com.apexucl.db.PlayerRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Controller (GRASP) for UC-07 Record Match Events & Final Scoreline and
 * UC-09 Manage Disciplinary Records & Suspensions.
 *
 * Low Coupling (GoF Observer): after a result is confirmed it only tells the
 * MatchResultPublisher; it never calls the league table.
 */
public class MatchdayController {

    public static final String COMPLETION_STATE_FINAL = "FINAL";

    private final Tournament tournament;
    private final FixtureRepository fixtureRepo;
    private final PlayerRepository playerRepo;
    private final MatchResultPublisher publisher;

    private Fixture current;          // fixture in the result logger
    private Fixture disciplineFixture; // fixture in the disciplinary panel

    public MatchdayController(Tournament tournament, FixtureRepository fixtureRepo,
                              PlayerRepository playerRepo, MatchResultPublisher publisher) {
        this.tournament = tournament;
        this.fixtureRepo = fixtureRepo;
        this.playerRepo = playerRepo;
        this.publisher = publisher;
    }

    // ---- UC-07 ----------------------------------------------------------------------------------------

    /** UC-07 steps 1-2: opens the event logger for a fixture that is still open. */
    public Fixture selectFixture(String fixtureId) {
        FixtureSchedule s = tournament.getSchedule();
        if (s == null || !s.isApproved()) {
            throw new IllegalStateException("The schedule must be approved before results are recorded.");
        }
        Fixture f = fixtureRepo.findById(fixtureId);                          // 1.1
        if (f == null) {
            throw new IllegalArgumentException("Unknown fixture " + fixtureId + ".");
        }
        if (f.getStatus() == FixtureStatus.COMPLETED) {
            throw new IllegalStateException("The result of " + f + " has already been confirmed.");
        }
        if (current != null && current != f) {
            current.discardDraftResult();
        }
        current = f;
        return f;
    }

    /** UC-07 step 3: the final home and away goals. */
    public void enterScore(int homeGoals, int awayGoals) {
        requireCurrent().createResult(homeGoals, awayGoals);                  // 2.1
    }

    /** UC-07 step 3: a key match event; the player is resolved from either squad. */
    public MatchEvent logMatchEvent(int minute, EventType eventType, String playerId) {
        Fixture f = requireCurrent();
        if (f.getResult() == null) {
            throw new IllegalStateException("Enter the score before logging events.");
        }
        Player player = tournament.findPlayer(playerId);
        if (player == null || !f.involves(player.getClub())) {
            throw new IllegalArgumentException("Choose a player from one of the two squads.");
        }
        return f.getResult().addEvent(minute, eventType, player);             // 3.1
    }

    public void removeEvent(MatchEvent event) {
        Fixture f = requireCurrent();
        if (f.getResult() != null) {
            f.getResult().removeEvent(event);
        }
    }

    /** UC-07 steps 4-5: returns the draft for the verification summary. */
    public MatchResult submitResult(String completionState) {
        Fixture f = requireCurrent();
        if (!COMPLETION_STATE_FINAL.equalsIgnoreCase(completionState)) {
            throw new IllegalArgumentException("Set the completion state to 'Final' before submitting.");
        }
        if (f.getResult() == null) {
            throw new IllegalArgumentException("Enter the home and away goals."); // extension 4a
        }
        return f.getResult();
    }

    /** UC-07 steps 6-8: confirms, saves and broadcasts the result. */
    public FixtureStatus confirmSubmission() {
        Fixture f = requireCurrent();
        MatchResult r = submitResult(COMPLETION_STATE_FINAL);
        FixtureStatus previous = f.getStatus();
        r.finalise();                                                         // 5.1
        f.setStatus(FixtureStatus.COMPLETED);                                 // 5.2
        try {
            fixtureRepo.save(f);                                              // 5.3
        } catch (RuntimeException e) {
            r.revertFinalisation();
            f.setStatus(previous);
            throw e;
        }
        current = null;
        publisher.notifyObservers(r);                                         // 5.4
        return FixtureStatus.COMPLETED;
    }

    /** Leaves the logger without saving. */
    public void cancelEntry() {
        if (current != null) {
            current.discardDraftResult();
            current = null;
        }
    }

    public Fixture getCurrentFixture() {
        return current;
    }

    /** Fixtures that still need a result, in calendar order. */
    public List<Fixture> getOpenFixtures() {
        List<Fixture> open = new ArrayList<>();
        FixtureSchedule s = tournament.getSchedule();
        if (s != null && s.isApproved()) {
            for (Fixture f : s.getFixtures()) {
                if (f.getStatus() != FixtureStatus.COMPLETED) {
                    open.add(f);
                }
            }
        }
        return open;
    }

    // ---- UC-09 ----------------------------------------------------------------------------------------

    /** UC-09 step 1: opens the incident panel and returns both squads. */
    public List<Player> openDisciplinaryPanel(String fixtureId) {
        FixtureSchedule s = tournament.getSchedule();
        if (s == null || !s.isApproved()) {
            throw new IllegalStateException("The schedule must be approved before cards are recorded.");
        }
        Fixture f = fixtureRepo.findById(fixtureId);                          // 1.1
        if (f == null) {
            throw new IllegalArgumentException("Unknown fixture " + fixtureId + ".");
        }
        disciplineFixture = f;
        List<Player> players = new ArrayList<>(f.getHomeClub().getSquad());
        players.addAll(f.getAwayClub().getSquad());
        return players;
    }

    /** UC-09 steps 2-7: logs the card and suspends the player when a threshold is reached. */
    public PlayerStatus recordCard(String playerId, String clubId, int minute, CardType cardType) {
        if (disciplineFixture == null) {
            throw new IllegalStateException("Open the disciplinary panel for a fixture first.");
        }
        Club club = tournament.findClub(clubId);
        if (club == null || !disciplineFixture.involves(club)) {
            throw new IllegalArgumentException("Choose one of the two clubs in this fixture.");
        }
        Player p = club.getPlayer(playerId);                                  // 2.1
        if (p == null) {
            throw new IllegalArgumentException("That player is not on the roster of " + club.getName() + "."); // 2a
        }
        DisciplinaryRecord d = p.addCard(cardType, minute, disciplineFixture);  // 2.2
        p.countYellowCards();                                                 // 2.2.2
        Suspension s = p.reachesSuspensionThreshold(d) ? p.suspend(d) : null;  // 2.2.3
        try {
            playerRepo.saveCard(d, s);
        } catch (RuntimeException e) {
            p.removeCard(d);
            throw e;
        }
        return s != null ? PlayerStatus.SUSPENDED : p.getStatus();
    }

    public void deleteCard(DisciplinaryRecord record) {
        Player p = record.getPlayer();
        p.removeCard(record);
        try {
            playerRepo.deleteCard(record);
        } catch (RuntimeException e) {
            p.restoreRecord(record);
            throw e;
        }
    }

    public Fixture getDisciplineFixture() {
        return disciplineFixture;
    }

    /** Cards shown in the open fixture. */
    public List<DisciplinaryRecord> getCardsForFixture() {
        List<DisciplinaryRecord> cards = new ArrayList<>();
        if (disciplineFixture == null) {
            return cards;
        }
        for (Club c : List.of(disciplineFixture.getHomeClub(), disciplineFixture.getAwayClub())) {
            for (Player p : c.getSquad()) {
                for (DisciplinaryRecord r : p.getDisciplinaryRecords()) {
                    if (r.getFixture() == disciplineFixture) {
                        cards.add(r);
                    }
                }
            }
        }
        cards.sort(Comparator.comparingInt(DisciplinaryRecord::getMinute));
        return cards;
    }

    /** UC-09 step 7: every suspension still to be served. */
    public List<Suspension> getSuspensionBulletin() {
        List<Suspension> list = new ArrayList<>();
        for (Club c : tournament.getClubs()) {
            int next = c.getNextMatchday();
            for (Player p : c.getSquad()) {
                for (Suspension s : p.getSuspensions()) {
                    if (s.isActive() && s.getStartMatchday() + s.getMatchesBanned() > next) {
                        list.add(s);
                    }
                }
            }
        }
        list.sort(Comparator.comparingInt(Suspension::getStartMatchday));
        return list;
    }

    private Fixture requireCurrent() {
        if (current == null) {
            throw new IllegalStateException("Select a fixture first.");
        }
        return current;
    }
}
