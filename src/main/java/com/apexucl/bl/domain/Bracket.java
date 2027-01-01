package com.apexucl.bl.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The fixed-path knockout bracket (UC-12): 8 Round of 16 ties, 4 quarter-finals,
 * 2 semi-finals and the Final, 15 slots in total.
 * Information Expert: the bracket knows its slots and where each winner goes next.
 */
public class Bracket {

    public static final int R16_SLOTS = 8;
    public static final int TOTAL_SLOTS = 15;

    private final String bracketId;
    private final LocalDateTime createdOn;
    private boolean isLocked;
    private final Map<Integer, KnockoutTie> slots = new TreeMap<>();

    public Bracket(String bracketId, LocalDateTime createdOn, boolean isLocked) {
        this.bracketId = bracketId;
        this.createdOn = createdOn;
        this.isLocked = isLocked;
    }

    /** UC-12 step 1.6: puts a tie into a slot (1-8 R16, 9-12 QF, 13-14 SF, 15 Final). */
    public void placeTie(int slot, KnockoutTie tie) {
        if (isLocked) {
            throw new IllegalStateException("The bracket is locked.");
        }
        if (slot < 1 || slot > TOTAL_SLOTS) {
            throw new IllegalArgumentException("Bracket slots are 1 to " + TOTAL_SLOTS + ".");
        }
        tie.setBracketSlot(slot);
        slots.put(slot, tie);
    }

    /** UC-12 step 2.1: fixes every path to the Final. */
    public void lock() {
        if (slots.size() != TOTAL_SLOTS) {
            throw new IllegalStateException("All " + TOTAL_SLOTS + " slots must be filled before locking.");
        }
        isLocked = true;
    }

    /** Used when loading the bracket from the database. */
    public void restoreTie(int slot, KnockoutTie tie) {
        tie.setBracketSlot(slot);
        slots.put(slot, tie);
    }

    /** Moves every decided winner into the next round's slot. */
    public void advanceWinners() {
        for (int slot = 1; slot < TOTAL_SLOTS; slot++) {
            KnockoutTie tie = slots.get(slot);
            if (tie == null) {
                continue;
            }
            KnockoutTie next = slots.get(nextSlot(slot));
            Club winner = tie.getAggregateWinner();
            if (next == null || winner == null) {
                continue;
            }
            if (slot % 2 == 1) {
                next.placeSeeded(winner);
            } else {
                next.placeUnseeded(winner);
            }
        }
    }

    /** Slot that receives the winner of the given slot. */
    public static int nextSlot(int slot) {
        if (slot <= 8) {
            return 8 + (slot + 1) / 2;
        }
        if (slot <= 12) {
            return 12 + (slot - 7) / 2;
        }
        return 15;
    }

    public static KnockoutStage stageForSlot(int slot) {
        if (slot <= 8) return KnockoutStage.R16;
        if (slot <= 12) return KnockoutStage.QF;
        if (slot <= 14) return KnockoutStage.SF;
        return KnockoutStage.FINAL;
    }

    public KnockoutTie getTie(int slot) {
        return slots.get(slot);
    }

    public List<KnockoutTie> getTiesByStage(KnockoutStage stage) {
        List<KnockoutTie> result = new ArrayList<>();
        for (Map.Entry<Integer, KnockoutTie> e : slots.entrySet()) {
            if (stageForSlot(e.getKey()) == stage) {
                result.add(e.getValue());
            }
        }
        return result;
    }

    public Club getChampion() {
        KnockoutTie fin = slots.get(TOTAL_SLOTS);
        return fin == null ? null : fin.getAggregateWinner();
    }

    public String getBracketId() { return bracketId; }
    public LocalDateTime getCreatedOn() { return createdOn; }
    public boolean isLocked() { return isLocked; }
    public Map<Integer, KnockoutTie> getSlots() { return Collections.unmodifiableMap(slots); }
}
