package com.apexucl.bl.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One of the four 9-club seeding pots (UC-03). Information Expert for its own capacity and lock. */
public class SeedingPot {

    public static final int CAPACITY = 9;

    private final int potNumber;
    private final int capacity;
    private boolean isLocked;
    private final List<Club> clubs = new ArrayList<>();

    public SeedingPot(int potNumber) {
        this(potNumber, CAPACITY, false);
    }

    public SeedingPot(int potNumber, int capacity, boolean isLocked) {
        if (potNumber < 1 || potNumber > 4) {
            throw new IllegalArgumentException("Pot number must be 1 to 4.");
        }
        this.potNumber = potNumber;
        this.capacity = capacity;
        this.isLocked = isLocked;
    }

    /** UC-03 step 4: places a club in this pot. */
    public void addClub(Club club) {
        if (isLocked) {
            throw new IllegalStateException("Pot " + potNumber + " is locked.");
        }
        if (clubs.size() >= capacity) {
            throw new IllegalStateException("Pot " + potNumber + " already holds " + capacity + " clubs.");
        }
        clubs.add(club);
        club.assignPot(potNumber);
    }

    /** UC-03 step 7: freezes the allocation. */
    public void lock() {
        if (clubs.size() != capacity) {
            throw new IllegalStateException("Pot " + potNumber + " needs exactly " + capacity + " clubs before locking.");
        }
        isLocked = true;
    }

    /** Used when loading a locked pot back from the database. */
    public void restoreClub(Club club) {
        clubs.add(club);
        club.restorePot(potNumber);
    }

    public boolean isFull() { return clubs.size() == capacity; }
    public int getPotNumber() { return potNumber; }
    public int getCapacity() { return capacity; }
    public boolean isLocked() { return isLocked; }
    public List<Club> getClubs() { return Collections.unmodifiableList(clubs); }

    @Override
    public String toString() {
        return "Pot " + potNumber;
    }
}
