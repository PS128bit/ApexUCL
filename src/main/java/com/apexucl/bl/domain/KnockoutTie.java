package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A knockout tie between a seeded and an unseeded club (UC-11, UC-12).
 *
 * Polymorphism: subclasses decide how many legs a tie has (createLegs) and how
 * its winner is decided (getAggregateWinner). Creator: a tie is composed of its
 * legs, so it creates them.
 */
public abstract class KnockoutTie {

    public static final String DECIDED_BY_AGGREGATE = "AGGREGATE";
    public static final String DECIDED_BY_EXTRA_TIME = "EXTRA_TIME";
    public static final String DECIDED_BY_PENALTIES = "PENALTIES";

    private final String tieId;
    private final KnockoutStage round;
    private Club seededClub;    // null until known (later bracket rounds)
    private Club unseededClub;
    private int seededAggregate;
    private int unseededAggregate;
    private String decidedBy;
    private Club deciderWinner; // set only when extra time / penalties decide a level tie
    private int bracketSlot;
    private boolean isConfirmed;
    private final List<KnockoutLeg> legs = new ArrayList<>();

    protected KnockoutTie(String tieId, KnockoutStage round, Club seededClub, Club unseededClub) {
        if (seededClub != null && seededClub == unseededClub) {
            throw new IllegalArgumentException("A club cannot be drawn against itself.");
        }
        this.tieId = tieId;
        this.round = round;
        this.seededClub = seededClub;
        this.unseededClub = unseededClub;
    }

    /** Creates the legs of this tie with their kick-offs. */
    public abstract void createLegs(List<LocalDateTime> kickOffs);

    /** The club that goes through, or null while the tie is still open. */
    public abstract Club getAggregateWinner();

    /** Number of legs this kind of tie is played over. */
    public abstract int getLegCount();

    /** Short description such as "Two legs" for the UI. */
    public abstract String getFormatLabel();

    /** Records the score of one leg (home goals first, as on the scoreboard). */
    public void recordLeg(int legNumber, int homeGoals, int awayGoals) {
        if (!hasBothClubs()) {
            throw new IllegalStateException("Both clubs must be known before results are entered.");
        }
        KnockoutLeg leg = getLeg(legNumber);
        if (legNumber > 1 && !getLeg(legNumber - 1).isPlayed()) {
            throw new IllegalStateException("Enter leg " + (legNumber - 1) + " first.");
        }
        leg.record(homeGoals, awayGoals);
        deciderWinner = null;
        decidedBy = null;
        recomputeAggregates();
        if (allLegsPlayed() && seededAggregate != unseededAggregate) {
            decidedBy = DECIDED_BY_AGGREGATE;
        }
    }

    /** UC-12 extension 3a: extra time or a penalty shoot-out settles a level tie. */
    public void resolveDecider(Club winner, String method) {
        if (!allLegsPlayed()) {
            throw new IllegalStateException("All legs must be played first.");
        }
        if (seededAggregate != unseededAggregate) {
            throw new IllegalStateException("The tie is already decided on aggregate.");
        }
        if (winner != seededClub && winner != unseededClub) {
            throw new IllegalArgumentException("The winner must be one of the two clubs.");
        }
        if (!DECIDED_BY_EXTRA_TIME.equals(method) && !DECIDED_BY_PENALTIES.equals(method)) {
            throw new IllegalArgumentException("Choose extra time or penalties.");
        }
        this.deciderWinner = winner;
        this.decidedBy = method;
    }

    /** Used by subclasses in createLegs(): replaces the legs of this tie. */
    protected final void setLegs(KnockoutLeg... newLegs) {
        legs.clear();
        legs.addAll(List.of(newLegs));
    }

    protected final void recomputeAggregates() {
        seededAggregate = 0;
        unseededAggregate = 0;
        for (KnockoutLeg leg : legs) {
            if (leg.isPlayed()) {
                seededAggregate += leg.seededGoals();
                unseededAggregate += leg.unseededGoals();
            }
        }
    }

    /** Shared winner rule once every leg is played: more goals wins, else the decider. */
    protected final Club winnerOnGoals() {
        if (!allLegsPlayed()) {
            return null;
        }
        if (seededAggregate > unseededAggregate) {
            return seededClub;
        }
        if (unseededAggregate > seededAggregate) {
            return unseededClub;
        }
        return deciderWinner;
    }

    public boolean allLegsPlayed() {
        if (legs.isEmpty()) {
            return false;
        }
        for (KnockoutLeg leg : legs) {
            if (!leg.isPlayed()) {
                return false;
            }
        }
        return true;
    }

    public boolean needsDecider() {
        return allLegsPlayed() && seededAggregate == unseededAggregate && deciderWinner == null;
    }

    public boolean isDecided() {
        return getAggregateWinner() != null;
    }

    public boolean hasBothClubs() {
        return seededClub != null && unseededClub != null;
    }

    public KnockoutLeg getLeg(int legNumber) {
        for (KnockoutLeg leg : legs) {
            if (leg.getLegNumber() == legNumber) {
                return leg;
            }
        }
        throw new IllegalArgumentException("This tie has no leg " + legNumber + ".");
    }

    /** Bracket progression: a later-round tie receives a winner from the previous round. */
    public void placeSeeded(Club club) { this.seededClub = club; }
    public void placeUnseeded(Club club) { this.unseededClub = club; }

    public void setBracketSlot(int bracketSlot) { this.bracketSlot = bracketSlot; }
    public void confirm() { this.isConfirmed = true; }

    /** Restores the decision fields from the database. */
    public void restoreDecision(String method, Club winner) {
        recomputeAggregates();
        this.decidedBy = method;
        if (DECIDED_BY_EXTRA_TIME.equals(method) || DECIDED_BY_PENALTIES.equals(method)) {
            this.deciderWinner = winner;
        }
    }

    /** Adds a leg loaded from the database. */
    public void restoreLeg(KnockoutLeg leg) {
        legs.add(leg);
    }

    public String getTieId() { return tieId; }
    public KnockoutStage getRound() { return round; }
    public Club getSeededClub() { return seededClub; }
    public Club getUnseededClub() { return unseededClub; }
    public int getSeededAggregate() { return seededAggregate; }
    public int getUnseededAggregate() { return unseededAggregate; }
    public String getDecidedBy() { return decidedBy; }
    public int getBracketSlot() { return bracketSlot; }
    public boolean isConfirmed() { return isConfirmed; }
    public List<KnockoutLeg> getLegs() { return Collections.unmodifiableList(legs); }

    public String getAggregateLabel() {
        return legs.stream().anyMatch(KnockoutLeg::isPlayed)
                ? seededAggregate + " - " + unseededAggregate : "-";
    }

    @Override
    public String toString() {
        String a = seededClub == null ? "TBD" : seededClub.getName();
        String b = unseededClub == null ? "TBD" : unseededClub.getName();
        return a + " vs " + b;
    }
}
