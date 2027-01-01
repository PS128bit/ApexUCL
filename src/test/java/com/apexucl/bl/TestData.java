package com.apexucl.bl;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.NationalAssociation;
import com.apexucl.bl.domain.SeedingPot;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.Venue;
import com.apexucl.bl.service.SampleDataProvider;
import com.apexucl.bl.service.UEFATieBreakerStrategy;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Builds the real 2025/26 tournament in memory for the unit tests (no database needed). */
public final class TestData {

    private TestData() {
    }

    public static final SampleDataProvider SAMPLES = new SampleDataProvider();

    /** 36 registered clubs with venues, squads and a league table. */
    public static Tournament registeredClubs() {
        Tournament t = new Tournament("UCL-2025-26", "2025/26", "Swiss model", null);
        Map<String, NationalAssociation> associations = new HashMap<>();
        for (SampleDataProvider.SampleAssociation a : SAMPLES.associations()) {
            associations.put(a.code(), new NationalAssociation(a.code(), a.name()));
        }
        for (SampleDataProvider.SampleClub sc : SAMPLES.clubs()) {
            Club c = t.registerClub(sc.code(), sc.name(), associations.get(sc.associationCode()), sc.coefficient());
            c.assignHomeVenue(new Venue("V-" + sc.code(), sc.stadium(), sc.city(), sc.capacity()));
            t.markTitleHolder(c, sc.titleHolder() || c.isTitleHolder());
            int n = 1;
            for (SampleDataProvider.SamplePlayer p : SAMPLES.squadOf(sc.code())) {
                c.addPlayer(sc.code() + "-" + String.format("%02d", n++), p.name(), p.shirtNumber(), p.position());
            }
        }
        t.setLeagueTable(new LeagueTable(new UEFATieBreakerStrategy(), UEFATieBreakerStrategy.defaultRules()));
        return t;
    }

    /** Clubs registered and the four pots locked. */
    public static Tournament lockedPots() {
        Tournament t = registeredClubs();
        for (SeedingPot p : t.createSeedingPots(new Random(7))) {
            p.lock();
        }
        t.getLeagueTable().initialise(t.getClubs());
        return t;
    }

    /** Locked pots plus the official 2025/26 schedule (approved, no results yet). */
    public static Tournament officialSchedule() {
        Tournament t = lockedPots();
        FixtureSchedule s = t.createSchedule();
        int[] counter = new int[9];
        for (SampleDataProvider.SampleFixture f : SAMPLES.officialFixtures()) {
            s.createFixture(String.format("MD%d-%02d", f.matchday(), ++counter[f.matchday()]),
                    t.findClub(f.homeCode()), t.findClub(f.awayCode()), f.matchday(), f.kickOff(), null);
        }
        s.approve();
        return t;
    }

    /** Applies every real 2025/26 result through the domain (as MatchdayController does). */
    public static void playOfficialResults(Tournament t) {
        for (SampleDataProvider.SampleFixture sf : SAMPLES.officialFixtures()) {
            Club home = t.findClub(sf.homeCode());
            for (Fixture f : home.getFixtures()) {
                if (f.getAwayClub() == t.findClub(sf.awayCode()) && f.isHome(home)) {
                    f.createResult(sf.homeGoals(), sf.awayGoals()).finalise();
                    f.setStatus(FixtureStatus.COMPLETED);
                    t.getLeagueTable().onResultConfirmed(f.getResult());
                }
            }
        }
    }
}
