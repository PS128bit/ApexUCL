package com.apexucl.bl.controller;

import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.TournamentStage;
import com.apexucl.bl.service.KnockoutTieFactory;
import com.apexucl.db.KnockoutRepository;
import com.apexucl.db.TournamentRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Controller (GRASP) for UC-11 Seed Knockout Play-off Pairings and
 * UC-12 Generate Round of 16 Bracket & Progression Tree, plus recording the
 * knockout leg results that both use cases depend on.
 */
public class KnockoutController {

    /** R16 slot order: the league rank of the direct qualifier placed in slots 1..8 (1 and 2 on opposite halves). */
    static final int[] R16_SLOT_RANKS = {1, 8, 4, 5, 2, 7, 3, 6};

    private final Tournament tournament;
    private final LeagueTable leagueTable;
    private final KnockoutTieFactory tieFactory;
    private final KnockoutRepository knockoutRepo;
    private final TournamentRepository tournamentRepo;

    private final List<KnockoutTie> draftTies = new ArrayList<>();
    private final List<String> pairingNotes = new ArrayList<>();

    public KnockoutController(Tournament tournament, LeagueTable leagueTable, KnockoutTieFactory tieFactory,
                              KnockoutRepository knockoutRepo, TournamentRepository tournamentRepo) {
        this.tournament = tournament;
        this.leagueTable = leagueTable;
        this.tieFactory = tieFactory;
        this.knockoutRepo = knockoutRepo;
        this.tournamentRepo = tournamentRepo;
    }

    // ---- UC-11 ----------------------------------------------------------------------------------------

    /**
     * UC-11 steps 1-5: pairs the seeded clubs (ranks 9-16) with the unseeded clubs
     * (ranks 17-24): 9 v 24, 10 v 23 ... 16 v 17. Extension 3a: a same-association
     * pairing swaps opponents with the neighbouring tie.
     */
    public List<KnockoutTie> generatePlayoffPairings() {
        if (!leagueTable.isFinal()) {
            throw new IllegalStateException("Partition the final league table into qualification tiers first.");
        }
        if (!tournament.getPlayoffTies().isEmpty()) {
            throw new IllegalStateException("The play-off pairings are already confirmed.");
        }
        List<StandingEntry> seeded = leagueTable.getEntriesByRank(9, 16);     // 1.1
        List<StandingEntry> unseeded = new ArrayList<>(leagueTable.getEntriesByRank(17, 24)); // 1.2
        Collections.reverse(unseeded); // unseeded.get(i) is now rank 24 - i

        pairingNotes.clear();
        List<Club> opponents = new ArrayList<>();
        for (StandingEntry e : unseeded) {
            opponents.add(e.getClub());                                        // 1.3
        }
        for (int i = 0; i < seeded.size(); i++) {
            Club s = seeded.get(i).getClub();
            if (s.sameAssociationAs(opponents.get(i))) {
                int j = i % 2 == 0 ? i + 1 : i - 1;                            // neighbouring tie
                if (!s.sameAssociationAs(opponents.get(j)) && !seeded.get(j).getClub().sameAssociationAs(opponents.get(i))) {
                    pairingNotes.add("Same-association clash " + s.getName() + " v " + opponents.get(i).getName()
                            + " avoided by swapping opponents with " + seeded.get(j).getClub().getName() + ".");
                    Collections.swap(opponents, i, j);
                }
            }
        }

        draftTies.clear();
        resetNumbering(KnockoutStage.PLAYOFF);
        for (int i = 0; i < seeded.size(); i++) {
            KnockoutTie tie = tieFactory.createTie(seeded.get(i).getClub(), opponents.get(i), KnockoutStage.PLAYOFF); // 1.4
            draftTies.add(tie);
        }
        return Collections.unmodifiableList(draftTies);
    }

    /** UC-11 steps 6-7: saves the 8 ties and moves the tournament into the play-offs. */
    public int confirmPairings() {
        if (draftTies.isEmpty()) {
            throw new IllegalStateException("Generate the play-off pairings first.");
        }
        tournament.clearPlayoffTies();
        for (KnockoutTie t : draftTies) {
            t.confirm();
            tournament.addTie(t);                                              // 2.1
        }
        try {
            knockoutRepo.savePlayoffTies(tournament.getPlayoffTies());
        } catch (RuntimeException e) {
            tournament.clearPlayoffTies();
            throw e;
        }
        draftTies.clear();
        tournament.advanceTo(TournamentStage.PLAYOFF);
        tournamentRepo.saveStage(tournament);
        return tournament.getPlayoffTies().size();
    }

    // ---- leg results (used by UC-12 precondition and the bracket) ---------------------------------------

    /** Records the score of one leg (home goals first). */
    public KnockoutTie recordLegResult(String tieId, int legNumber, int homeGoals, int awayGoals) {
        KnockoutTie tie = requireTie(tieId);
        tie.recordLeg(legNumber, homeGoals, awayGoals);
        afterTieChange(tie);
        return tie;
    }

    /** UC-12 extension 3a: extra time or penalties decide a level tie. */
    public KnockoutTie resolveTie(String tieId, String winnerClubId, String method) {
        KnockoutTie tie = requireTie(tieId);
        tie.resolveDecider(tournament.findClub(winnerClubId), method);
        afterTieChange(tie);
        return tie;
    }

    private void afterTieChange(KnockoutTie tie) {
        Bracket b = tournament.getBracket();
        boolean inBracket = b != null && b.getTie(tie.getBracketSlot()) == tie;
        if (inBracket) {
            b.advanceWinners();
            knockoutRepo.saveBracket(b);
            updateStageFromBracket(b);
        } else {
            knockoutRepo.saveTie(tie, null);
        }
    }

    private void updateStageFromBracket(Bracket b) {
        TournamentStage stage = TournamentStage.ROUND_OF_16;
        if (allDecided(b, KnockoutStage.R16)) stage = TournamentStage.QUARTER_FINAL;
        if (allDecided(b, KnockoutStage.QF)) stage = TournamentStage.SEMI_FINAL;
        if (allDecided(b, KnockoutStage.SF)) stage = TournamentStage.FINAL;
        if (stage != tournament.getCurrentStage()) {
            tournament.advanceTo(stage);
            tournamentRepo.saveStage(tournament);
        }
    }

    private static boolean allDecided(Bracket b, KnockoutStage stage) {
        for (KnockoutTie t : b.getTiesByStage(stage)) {
            if (!t.isDecided()) {
                return false;
            }
        }
        return true;
    }

    private KnockoutTie requireTie(String tieId) {
        KnockoutTie tie = tournament.findTie(tieId);
        if (tie == null) {
            throw new IllegalArgumentException("Unknown tie " + tieId + ".");
        }
        Bracket b = tournament.getBracket();
        if (b != null && b.getTie(tie.getBracketSlot()) == tie && !b.isLocked()) {
            throw new IllegalStateException("Lock the bracket before entering knockout results.");
        }
        return tie;
    }

    // ---- UC-12 ----------------------------------------------------------------------------------------

    /**
     * UC-12 steps 1-5: builds the fixed-path bracket. Rank k of the league meets the
     * winner of the play-off tie whose seeded club finished 17 - k; the top 8 host leg 2.
     */
    public Bracket initializeRound16Tree() {
        List<KnockoutTie> playoffs = tournament.getPlayoffTies();
        if (playoffs.size() != 8) {
            throw new IllegalStateException("Confirm the 8 play-off ties first.");
        }
        for (KnockoutTie t : playoffs) {
            if (!t.isDecided()) {
                throw new IllegalStateException("Play-off " + t + " has no winner yet.");
            }
        }
        List<StandingEntry> direct = leagueTable.getEntriesByRank(1, 8);       // 1.1
        Bracket b = tournament.createBracket();                                // 1.4
        resetNumbering(KnockoutStage.R16);
        resetNumbering(KnockoutStage.QF);
        resetNumbering(KnockoutStage.SF);
        resetNumbering(KnockoutStage.FINAL);
        for (int slot = 1; slot <= Bracket.R16_SLOTS; slot++) {
            int rank = R16_SLOT_RANKS[slot - 1];
            Club top = direct.get(rank - 1).getClub();                         // 1.2
            Club winner = playoffWinnerForSeedRank(17 - rank, playoffs);       // 1.3
            KnockoutTie r16 = tieFactory.createTie(top, winner, KnockoutStage.R16); // 1.5
            b.placeTie(slot, r16);                                             // 1.6
        }
        for (int slot = Bracket.R16_SLOTS + 1; slot <= Bracket.TOTAL_SLOTS; slot++) {
            b.placeTie(slot, tieFactory.createTie(null, null, Bracket.stageForSlot(slot)));
        }
        return b;
    }

    /** UC-12 step 6: locks every path to the Final and saves the bracket. */
    public boolean lockBracket() {
        Bracket b = tournament.getBracket();
        if (b == null) {
            throw new IllegalStateException("Initialise the Round of 16 tree first.");
        }
        b.lock();                                                              // 2.1
        for (KnockoutTie t : b.getSlots().values()) {
            t.confirm();
        }
        knockoutRepo.saveBracket(b);
        tournament.advanceTo(TournamentStage.ROUND_OF_16);
        tournamentRepo.saveStage(tournament);
        return true;
    }

    private Club playoffWinnerForSeedRank(int seededRank, List<KnockoutTie> playoffs) {
        for (KnockoutTie t : playoffs) {
            StandingEntry e = leagueTable.getEntry(t.getSeededClub());
            if (e != null && e.getRank() == seededRank) {
                return t.getAggregateWinner();
            }
        }
        throw new IllegalStateException("No play-off tie for league rank " + seededRank + ".");
    }

    private void resetNumbering(KnockoutStage stage) {
        tieFactory.resetNumbering(stage);
    }

    // ---- queries --------------------------------------------------------------------------------------

    public List<KnockoutTie> getDraftTies() {
        return Collections.unmodifiableList(draftTies);
    }

    public List<KnockoutTie> getPlayoffTies() {
        return tournament.getPlayoffTies();
    }

    public List<String> getPairingNotes() {
        return Collections.unmodifiableList(pairingNotes);
    }

    public Bracket getBracket() {
        return tournament.getBracket();
    }

    public boolean isTableFinal() {
        return leagueTable.isFinal();
    }
}
