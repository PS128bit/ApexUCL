package com.apexucl.bl.controller;

import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.KnockoutLeg;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.NationalAssociation;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.Venue;
import com.apexucl.bl.service.SampleDataProvider;
import com.apexucl.bl.service.SampleDataProvider.SampleClub;
import com.apexucl.bl.service.SampleDataProvider.SampleFixture;
import com.apexucl.bl.service.SampleDataProvider.SamplePlayer;
import com.apexucl.db.ClubRepository;
import com.apexucl.db.PlayerRepository;
import com.apexucl.db.TournamentRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;

/**
 * Demo tools for the presentation (not part of the 12 use cases): load the real
 * 2025/26 clubs and fixtures, replay the real results and simulate the rest.
 * Results always go through MatchdayController and KnockoutController, so the
 * Observer, the table and the database behave exactly as in live use.
 */
public class DemoController {

    /** The club left out by "register 35 clubs" so UC-02 can be shown live. */
    public static final String LIVE_DEMO_CLUB = "KAI";

    private final Tournament tournament;
    private final ClubRepository clubRepo;
    private final PlayerRepository playerRepo;
    private final TournamentRepository tournamentRepo;
    private final MatchdayController matchday;
    private final KnockoutController knockout;
    private final SampleDataProvider samples;
    private final Random random = new Random();

    public DemoController(Tournament tournament, ClubRepository clubRepo, PlayerRepository playerRepo,
                          TournamentRepository tournamentRepo, MatchdayController matchday,
                          KnockoutController knockout, SampleDataProvider samples) {
        this.tournament = tournament;
        this.clubRepo = clubRepo;
        this.playerRepo = playerRepo;
        this.tournamentRepo = tournamentRepo;
        this.matchday = matchday;
        this.knockout = knockout;
        this.samples = samples;
    }

    /** Registers the 2025/26 league phase clubs with their stadiums and sample squads. */
    public int registerSampleClubs(boolean leaveOneForLiveDemo) {
        tournament.requireRegistrationOpen();
        List<Club> added = new ArrayList<>();
        List<Player> players = new ArrayList<>();
        for (SampleClub sc : samples.clubs()) {
            if (leaveOneForLiveDemo && sc.code().equals(LIVE_DEMO_CLUB)) {
                continue;
            }
            if (tournament.findClubByName(sc.name()) != null || tournament.findClub(sc.code()) != null) {
                continue;
            }
            if (tournament.getClubs().size() >= tournament.getNumberOfClubs()) {
                break;
            }
            NationalAssociation na = clubRepo.findAssociation(sc.associationCode());
            Club c = tournament.registerClub(sc.code(), sc.name(), na, sc.coefficient());
            c.assignHomeVenue(new Venue("V-" + sc.code(), sc.stadium(), sc.city(), sc.capacity()));
            if (sc.titleHolder()) {
                tournament.markTitleHolder(c, true);
            }
            players.addAll(addSquad(c, sc.code()));
            added.add(c);
        }
        try {
            clubRepo.saveAll(added);
            playerRepo.saveAll(players);
        } catch (RuntimeException e) {
            for (Club c : added) {
                tournament.removeClub(c);
            }
            throw e;
        }
        return added.size();
    }

    /** Gives every registered 2025/26 club without players its sample squad. */
    public int addSampleSquads() {
        List<Player> players = new ArrayList<>();
        for (SampleClub sc : samples.clubs()) {
            Club c = tournament.findClubByName(sc.name());
            if (c != null && c.getSquad().isEmpty()) {
                players.addAll(addSquad(c, sc.code()));
            }
        }
        playerRepo.saveAll(players);
        return players.size();
    }

    private List<Player> addSquad(Club c, String sampleCode) {
        List<Player> list = new ArrayList<>();
        int n = 1;
        for (SamplePlayer sp : samples.squadOf(sampleCode)) {
            list.add(c.addPlayer(c.getClubId() + "-" + String.format("%02d", n++), sp.name(), sp.shirtNumber(), sp.position()));
        }
        return list;
    }

    /** Builds the official 2025/26 schedule (real dates) as a draft for the Admin to audit and approve. */
    public FixtureSchedule importOfficialFixtures() {
        if (!tournament.arePotsLocked()) {
            throw new IllegalStateException("Lock the seeding pots first.");
        }
        List<SampleFixture> official = samples.officialFixtures();
        for (SampleFixture sf : official) {
            if (clubFor(sf.homeCode()) == null || clubFor(sf.awayCode()) == null) {
                throw new IllegalStateException("The official fixtures need all 36 clubs of 2025/26 to be registered.");
            }
        }
        FixtureSchedule s = tournament.createSchedule();
        int[] counter = new int[9];
        for (SampleFixture sf : official) {
            String id = String.format("MD%d-%02d", sf.matchday(), ++counter[sf.matchday()]);
            s.createFixture(id, clubFor(sf.homeCode()), clubFor(sf.awayCode()), sf.matchday(), sf.kickOff(), null);
        }
        return s;
    }

    /** Replays the real 2025/26 scores of every open fixture up to the given matchday. */
    public int applyOfficialResults(int upToMatchday, IntConsumer progress) {
        requireApprovedSchedule();
        int applied = 0;
        for (SampleFixture sf : samples.officialFixtures()) {
            if (sf.matchday() > upToMatchday) {
                continue;
            }
            Fixture f = findOpen(clubFor(sf.homeCode()), clubFor(sf.awayCode()));
            if (f == null) {
                continue; // already played, or this schedule does not contain the real pairing
            }
            record(f, sf.homeGoals(), sf.awayGoals());
            applied++;
            if (progress != null) {
                progress.accept(applied);
            }
        }
        return applied;
    }

    /** Gives every open fixture up to the matchday a random but plausible score. */
    public int simulateResults(int upToMatchday, IntConsumer progress) {
        FixtureSchedule s = requireApprovedSchedule();
        int done = 0;
        for (Fixture f : s.getFixtures()) {
            if (f.getMatchday() <= upToMatchday && f.getStatus() != FixtureStatus.COMPLETED) {
                record(f, goals(f.getHomeClub(), f.getAwayClub(), true), goals(f.getAwayClub(), f.getHomeClub(), false));
                done++;
                if (progress != null) {
                    progress.accept(done);
                }
            }
        }
        return done;
    }

    /** Plays every open leg of the current knockout round with random scores. */
    public int simulateKnockoutRound() {
        Bracket b = tournament.getBracket();
        List<KnockoutTie> ties = b != null && b.isLocked() ? currentRound(b) : tournament.getPlayoffTies();
        int legs = 0;
        for (KnockoutTie t : ties) {
            if (!t.hasBothClubs() || t.isDecided()) {
                continue;
            }
            for (KnockoutLeg leg : t.getLegs()) {
                if (!leg.isPlayed()) {
                    knockout.recordLegResult(t.getTieId(), leg.getLegNumber(),
                            goals(leg.getHomeClub(), leg.getAwayClub(), leg.getTie().getLegCount() > 1),
                            goals(leg.getAwayClub(), leg.getHomeClub(), false));
                    legs++;
                }
            }
            if (t.needsDecider()) {
                Club winner = random.nextBoolean() ? t.getSeededClub() : t.getUnseededClub();
                knockout.resolveTie(t.getTieId(), winner.getClubId(),
                        random.nextInt(3) == 0 ? KnockoutTie.DECIDED_BY_EXTRA_TIME : KnockoutTie.DECIDED_BY_PENALTIES);
            }
        }
        return legs;
    }

    /** Deletes every season record (clubs, fixtures, results, knockouts). Users and reference data stay. */
    public void resetSeason() {
        tournamentRepo.resetSeason(tournament);
    }

    // ---- helpers ------------------------------------------------------------------------------------

    private void record(Fixture f, int homeGoals, int awayGoals) {
        matchday.selectFixture(f.getFixtureId());
        matchday.enterScore(homeGoals, awayGoals);
        matchday.submitResult(MatchdayController.COMPLETION_STATE_FINAL);
        matchday.confirmSubmission();
    }

    private List<KnockoutTie> currentRound(Bracket b) {
        for (KnockoutStage stage : List.of(KnockoutStage.R16, KnockoutStage.QF, KnockoutStage.SF, KnockoutStage.FINAL)) {
            List<KnockoutTie> round = b.getTiesByStage(stage);
            if (round.stream().anyMatch(t -> !t.isDecided())) {
                return round;
            }
        }
        return List.of();
    }

    /** Poisson-distributed goals, weighted by the two coefficients plus a small home advantage. */
    private int goals(Club team, Club opponent, boolean home) {
        double a = team.getCoefficient() + 25;
        double b = opponent.getCoefficient() + 25;
        double lambda = 2.6 * a / (a + b) + (home ? 0.25 : 0);
        double limit = Math.exp(-lambda);
        double p = 1;
        int k = 0;
        do {
            k++;
            p *= random.nextDouble();
        } while (p > limit);
        return Math.min(k - 1, 7);
    }

    private Club clubFor(String sampleCode) {
        Club c = tournament.findClub(sampleCode);
        if (c != null) {
            return c;
        }
        for (SampleClub sc : samples.clubs()) {
            if (sc.code().equals(sampleCode)) {
                return tournament.findClubByName(sc.name());
            }
        }
        return null;
    }

    private Fixture findOpen(Club home, Club away) {
        FixtureSchedule s = tournament.getSchedule();
        for (Fixture f : home.getFixtures()) {
            if (f.getHomeClub() == home && f.getAwayClub() == away && f.getStatus() != FixtureStatus.COMPLETED
                    && s.findFixture(f.getFixtureId()) == f) {
                return f;
            }
        }
        return null;
    }

    private FixtureSchedule requireApprovedSchedule() {
        FixtureSchedule s = tournament.getSchedule();
        if (s == null || !s.isApproved()) {
            throw new IllegalStateException("Approve the fixture schedule first.");
        }
        return s;
    }
}
