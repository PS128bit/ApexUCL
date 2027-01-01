package com.apexucl.bl.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A rostered player.
 *
 * Creator: a player creates his own DisciplinaryRecords and Suspensions.
 * Information Expert: a player counts his own cards and knows whether he is
 * suspended for a given matchday (UC-09).
 */
public class Player {

    /** UC-09 step 5: every third yellow card triggers a one-match ban. */
    public static final int YELLOW_CARD_THRESHOLD = 3;

    private final String playerId;
    private String name;
    private int shirtNumber;
    private String position;
    private final Club club;

    private final List<DisciplinaryRecord> disciplinaryRecords = new ArrayList<>();
    private final List<Suspension> suspensions = new ArrayList<>();

    Player(String playerId, String name, int shirtNumber, String position, Club club) {
        if (playerId == null || playerId.isBlank()) {
            throw new IllegalArgumentException("Player ID is required.");
        }
        this.playerId = playerId;
        this.club = club;
        updateDetails(name, shirtNumber, position);
    }

    public final void updateDetails(String newName, int newShirtNumber, String newPosition) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Player name is required.");
        }
        if (newShirtNumber < 1 || newShirtNumber > 99) {
            throw new IllegalArgumentException("Shirt number must be between 1 and 99.");
        }
        this.name = newName.trim();
        this.shirtNumber = newShirtNumber;
        this.position = newPosition == null ? "" : newPosition.trim();
    }

    // ---- UC-09 ---------------------------------------------------------------------------

    /** UC-09 step 2.2: logs a card shown in the given fixture. */
    public DisciplinaryRecord addCard(CardType cardType, int minute, Fixture fixture) {
        if (cardType == null) {
            throw new IllegalArgumentException("Select a card type.");
        }
        if (minute < 1 || minute > 120) {
            throw new IllegalArgumentException("Minute must be between 1 and 120.");
        }
        if (fixture == null || !fixture.involves(club)) {
            throw new IllegalArgumentException(name + " is not rostered for this fixture."); // ext 2a
        }
        String recordId = fixture.getFixtureId() + "-" + playerId + "-" + cardType.name().charAt(0) + minute;
        for (DisciplinaryRecord r : disciplinaryRecords) {
            if (r.getRecordId().equals(recordId)) {
                throw new IllegalArgumentException("This card has already been recorded.");
            }
        }
        DisciplinaryRecord record = new DisciplinaryRecord(recordId, cardType, minute,
                fixture.getKickOff() == null ? LocalDate.now() : fixture.getKickOff().toLocalDate(),
                fixture, this);
        disciplinaryRecords.add(record);
        return record;
    }

    /** UC-09 step 2.2.2: yellow cards collected across the league phase. */
    public int countYellowCards() {
        int count = 0;
        for (DisciplinaryRecord r : disciplinaryRecords) {
            if (r.getCardType() == CardType.YELLOW) {
                count++;
            }
        }
        return count;
    }

    /** UC-09 step 5: does this new card reach a suspension threshold? */
    public boolean reachesSuspensionThreshold(DisciplinaryRecord latest) {
        if (latest.getCardType() == CardType.RED) {
            return true;
        }
        int yellows = countYellowCards();
        return yellows > 0 && yellows % YELLOW_CARD_THRESHOLD == 0;
    }

    /** UC-09 step 6: creates a one-match ban starting from the next matchday. */
    public Suspension suspend(DisciplinaryRecord trigger) {
        String reason = trigger.getCardType() == CardType.RED
                ? "Red card (" + trigger.getMinute() + "')"
                : countYellowCards() + " yellow cards";
        Suspension s = new Suspension("SUS-" + trigger.getRecordId(), reason, 1,
                trigger.getFixture().getMatchday() + 1, true, trigger);
        suspensions.add(s);
        return s;
    }

    /** Removes a card logged by mistake, together with any ban it triggered. */
    public void removeCard(DisciplinaryRecord record) {
        disciplinaryRecords.remove(record);
        suspensions.removeIf(s -> s.getTriggeredBy() == record);
    }

    public boolean isSuspendedFor(int matchday) {
        for (Suspension s : suspensions) {
            if (s.covers(matchday)) {
                return true;
            }
        }
        return false;
    }

    /** Current status, judged against this club's next matchday. */
    public PlayerStatus getStatus() {
        return isSuspendedFor(club.getNextMatchday()) ? PlayerStatus.SUSPENDED : PlayerStatus.AVAILABLE;
    }

    // ---- restore from database -------------------------------------------------------------

    public void restoreRecord(DisciplinaryRecord record) {
        disciplinaryRecords.add(record);
    }

    public void restoreSuspension(Suspension suspension) {
        suspensions.add(suspension);
    }

    // ---- accessors ---------------------------------------------------------------------------

    public String getPlayerId() { return playerId; }
    public String getName() { return name; }
    public int getShirtNumber() { return shirtNumber; }
    public String getPosition() { return position; }
    public Club getClub() { return club; }
    public List<DisciplinaryRecord> getDisciplinaryRecords() { return Collections.unmodifiableList(disciplinaryRecords); }
    public List<Suspension> getSuspensions() { return Collections.unmodifiableList(suspensions); }

    @Override
    public String toString() {
        return "#" + shirtNumber + " " + name + " (" + club.getName() + ")";
    }
}
