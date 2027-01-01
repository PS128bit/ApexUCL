package com.apexucl.bl.service;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.SeedingPot;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Pure Fabrication / High Cohesion: the backtracking constraint solver that builds
 * the 144 league phase fixtures (UC-04).
 *
 * Phase 1 - pairing. For every ordered pair of pots (P, Q) it finds a one-to-one
 * matching in which each club of pot P hosts one club of pot Q. Sixteen such
 * matchings give every club exactly one home and one away game against each pot,
 * i.e. 8 opponents, 4 home and 4 away. Country protection and the limit of two
 * opponents per foreign association are enforced while pairing.
 *
 * Phase 2 - calendar. It colours the 144 matches with 8 matchdays so that every
 * club plays exactly once per matchday, then gives each match a kick-off slot.
 *
 * If either phase reaches a dead end it starts again with a fresh random seed
 * (UC-04 extension 3a).
 */
public class SwissFixtureGenerator {

    public static final int MAX_ATTEMPTS = 300;
    private static final int PAIRING_NODE_LIMIT = 20_000;
    private static final int CALENDAR_NODE_LIMIT = 60_000;

    private final SeasonCalendar calendar;
    private final Random random;
    private int lastAttempts;

    // working state for one attempt
    private int n;
    private int[] potOf;
    private int[] assocOf;
    private boolean[][] met;
    private int[][] assocCount;
    private int nodes;

    public SwissFixtureGenerator(SeasonCalendar calendar, Random random) {
        this.calendar = calendar;
        this.random = random;
    }

    public SwissFixtureGenerator(SeasonCalendar calendar) {
        this(calendar, new Random());
    }

    /** UC-04 step 1.3: fills the schedule with 144 fixtures. */
    public void generate(List<SeedingPot> pots, FixtureSchedule schedule) {
        List<Club> clubs = flatten(pots);
        prepare(pots, clubs);
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            List<int[]> pairs = buildPairings();
            if (pairs == null) {
                continue;
            }
            int[] matchday = assignMatchdays(pairs);
            if (matchday == null) {
                continue;
            }
            writeFixtures(clubs, pairs, matchday, schedule);
            lastAttempts = attempt;
            return;
        }
        throw new FixtureGenerationException("No valid schedule was found after " + MAX_ATTEMPTS
                + " attempts. Check the pot allocations and try again.");
    }

    /** How many restarts the last successful run needed (shown in the UI). */
    public int getLastAttempts() {
        return lastAttempts;
    }

    // ---- set-up --------------------------------------------------------------------------------

    private static List<Club> flatten(List<SeedingPot> pots) {
        if (pots == null || pots.size() != 4) {
            throw new IllegalArgumentException("Four seeding pots are required.");
        }
        List<Club> clubs = new ArrayList<>();
        for (SeedingPot pot : pots) {
            if (pot.getClubs().size() != SeedingPot.CAPACITY) {
                throw new IllegalArgumentException(pot + " must hold " + SeedingPot.CAPACITY + " clubs.");
            }
            clubs.addAll(pot.getClubs());
        }
        return clubs;
    }

    private void prepare(List<SeedingPot> pots, List<Club> clubs) {
        n = clubs.size();
        potOf = new int[n];
        assocOf = new int[n];
        Map<String, Integer> assocIndex = new HashMap<>();
        for (int i = 0; i < n; i++) {
            potOf[i] = i / SeedingPot.CAPACITY;
            String code = clubs.get(i).getAssociation().getCode();
            assocOf[i] = assocIndex.computeIfAbsent(code, k -> assocIndex.size());
        }
        assocCount = new int[n][assocIndex.size()];
        met = new boolean[n][n];
    }

    // ---- phase 1: pairing ---------------------------------------------------------------------------

    private List<int[]> buildPairings() {
        for (boolean[] row : met) {
            java.util.Arrays.fill(row, false);
        }
        for (int[] row : assocCount) {
            java.util.Arrays.fill(row, 0);
        }
        List<int[]> potPairs = new ArrayList<>();
        for (int p = 0; p < 4; p++) {
            for (int q = 0; q < 4; q++) {
                potPairs.add(new int[]{p, q});
            }
        }
        Collections.shuffle(potPairs, random);

        List<int[]> matches = new ArrayList<>();
        for (int[] pq : potPairs) {
            int[] hostOf = new int[SeedingPot.CAPACITY];
            java.util.Arrays.fill(hostOf, -1);
            nodes = 0;
            if (!matchPots(pq[0], pq[1], hostOf, new boolean[SeedingPot.CAPACITY], 0)) {
                return null; // dead end: restart with a new random order
            }
            for (int s = 0; s < SeedingPot.CAPACITY; s++) {
                matches.add(new int[]{pq[0] * 9 + s, pq[1] * 9 + hostOf[s]});
            }
        }
        return matches;
    }

    /** Depth-first search for a matching where each club of pot p hosts one club of pot q. */
    private boolean matchPots(int p, int q, int[] hostOf, boolean[] targetUsed, int assigned) {
        if (assigned == SeedingPot.CAPACITY) {
            return true;
        }
        if (++nodes > PAIRING_NODE_LIMIT) {
            return false;
        }
        // Most constrained source first.
        int bestSource = -1;
        List<Integer> bestOptions = null;
        for (int s = 0; s < SeedingPot.CAPACITY; s++) {
            if (hostOf[s] != -1) {
                continue;
            }
            List<Integer> options = new ArrayList<>();
            for (int t = 0; t < SeedingPot.CAPACITY; t++) {
                if (!targetUsed[t] && canMeet(p * 9 + s, q * 9 + t)) {
                    options.add(t);
                }
            }
            if (options.isEmpty()) {
                return false;
            }
            if (bestOptions == null || options.size() < bestOptions.size()) {
                bestSource = s;
                bestOptions = options;
            }
        }
        Collections.shuffle(bestOptions, random);
        for (int t : bestOptions) {
            int home = p * 9 + bestSource;
            int away = q * 9 + t;
            meet(home, away, +1);
            hostOf[bestSource] = t;
            targetUsed[t] = true;
            if (matchPots(p, q, hostOf, targetUsed, assigned + 1)) {
                return true;
            }
            meet(home, away, -1);
            hostOf[bestSource] = -1;
            targetUsed[t] = false;
        }
        return false;
    }

    private boolean canMeet(int a, int b) {
        return a != b
                && !met[a][b]
                && assocOf[a] != assocOf[b]                                                    // country protection
                && assocCount[a][assocOf[b]] < ForeignAssociationLimitRule.MAX_OPPONENTS_PER_ASSOCIATION
                && assocCount[b][assocOf[a]] < ForeignAssociationLimitRule.MAX_OPPONENTS_PER_ASSOCIATION;
    }

    private void meet(int a, int b, int delta) {
        boolean value = delta > 0;
        met[a][b] = value;
        met[b][a] = value;
        assocCount[a][assocOf[b]] += delta;
        assocCount[b][assocOf[a]] += delta;
    }

    // ---- phase 2: matchdays ----------------------------------------------------------------------------

    private int[] assignMatchdays(List<int[]> pairs) {
        int m = pairs.size();
        int[] colour = new int[m];
        java.util.Arrays.fill(colour, -1);
        int[] usedColours = new int[n]; // bit mask of matchdays already used by each club
        nodes = 0;
        return colourEdges(pairs, colour, usedColours, 0) ? colour : null;
    }

    private boolean colourEdges(List<int[]> pairs, int[] colour, int[] used, int done) {
        if (done == pairs.size()) {
            return true;
        }
        if (++nodes > CALENDAR_NODE_LIMIT) {
            return false;
        }
        int full = (1 << FixtureSchedule.MATCHDAYS) - 1;
        int best = -1;
        int bestFree = 0;
        int bestCount = Integer.MAX_VALUE;
        for (int e = 0; e < pairs.size(); e++) {
            if (colour[e] != -1) {
                continue;
            }
            int free = full & ~used[pairs.get(e)[0]] & ~used[pairs.get(e)[1]];
            int count = Integer.bitCount(free);
            if (count == 0) {
                return false;
            }
            if (count < bestCount) {
                best = e;
                bestFree = free;
                bestCount = count;
                if (count == 1) {
                    break;
                }
            }
        }
        List<Integer> options = new ArrayList<>();
        for (int c = 0; c < FixtureSchedule.MATCHDAYS; c++) {
            if ((bestFree & (1 << c)) != 0) {
                options.add(c);
            }
        }
        Collections.shuffle(options, random);
        int a = pairs.get(best)[0];
        int b = pairs.get(best)[1];
        for (int c : options) {
            colour[best] = c;
            used[a] |= 1 << c;
            used[b] |= 1 << c;
            if (colourEdges(pairs, colour, used, done + 1)) {
                return true;
            }
            colour[best] = -1;
            used[a] &= ~(1 << c);
            used[b] &= ~(1 << c);
        }
        return false;
    }

    // ---- output ---------------------------------------------------------------------------------------

    private void writeFixtures(List<Club> clubs, List<int[]> pairs, int[] matchday, FixtureSchedule schedule) {
        Map<Integer, List<int[]>> byMatchday = new HashMap<>();
        for (int e = 0; e < pairs.size(); e++) {
            byMatchday.computeIfAbsent(matchday[e] + 1, k -> new ArrayList<>()).add(pairs.get(e));
        }
        for (int md = 1; md <= FixtureSchedule.MATCHDAYS; md++) {
            List<int[]> games = byMatchday.getOrDefault(md, List.of());
            List<LocalDateTime> slots = new ArrayList<>(calendar.leagueKickOffs(md));
            Collections.shuffle(slots, random);
            for (int i = 0; i < games.size(); i++) {
                Fixture f = schedule.createFixture(clubs.get(games.get(i)[0]), clubs.get(games.get(i)[1]), md);
                f.assignKickOff(slots.get(i % slots.size()));
            }
        }
    }
}
