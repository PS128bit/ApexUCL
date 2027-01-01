package com.apexucl.bl;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.QualificationTier;
import com.apexucl.bl.domain.SeedingPot;
import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.ValidationReport;
import com.apexucl.bl.service.CountryProtectionRule;
import com.apexucl.bl.service.ForeignAssociationLimitRule;
import com.apexucl.bl.service.HomeAwayBalanceRule;
import com.apexucl.bl.service.ScheduleValidator;
import com.apexucl.bl.service.SeasonCalendar;
import com.apexucl.bl.service.SwissFixtureGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-03, UC-04, UC-05, UC-08 and UC-10 against the real 2025/26 data. */
class LeaguePhaseTest {

    private static final ScheduleValidator VALIDATOR = new ScheduleValidator(List.of(
            new CountryProtectionRule(), new ForeignAssociationLimitRule(), new HomeAwayBalanceRule()));

    @Test
    void seedingReproducesTheReal2025_26Pots() {
        Tournament t = TestData.registeredClubs();
        List<SeedingPot> pots = t.createSeedingPots(new Random(1));
        assertEquals("Paris Saint-Germain", pots.get(0).getClubs().get(0).getName()); // title holder, Pot 1 slot 1
        assertEquals("Real Madrid", pots.get(0).getClubs().get(1).getName());
        assertEquals("Arsenal", pots.get(1).getClubs().get(0).getName());
        assertEquals("Tottenham Hotspur", pots.get(2).getClubs().get(0).getName());
        assertEquals("Kairat", pots.get(3).getClubs().get(8).getName());
        for (SeedingPot p : pots) {
            assertEquals(9, p.getClubs().size());
        }
    }

    @Test
    void generatorBuildsAValidSwissSchedule() {
        Tournament t = TestData.lockedPots();
        for (int seed = 0; seed < 10; seed++) {
            FixtureSchedule s = t.createSchedule();
            new SwissFixtureGenerator(new SeasonCalendar(), new Random(seed)).generate(t.getPots(), s);
            assertEquals(144, s.getTotalFixtures());
            ValidationReport r = VALIDATOR.validate(s);
            assertTrue(r.isCompliant(), r.getSummary());
            for (Club c : t.getClubs()) {
                Set<Integer> matchdays = new HashSet<>();
                int[] home = new int[4];
                int[] away = new int[4];
                for (Fixture f : c.getFixtures()) {
                    matchdays.add(f.getMatchday());
                    int pot = f.getOpponentOf(c).getPotNumber() - 1;
                    if (f.isHome(c)) {
                        home[pot]++;
                    } else {
                        away[pot]++;
                    }
                }
                assertEquals(8, matchdays.size(), c + " plays once per matchday");
                for (int p = 0; p < 4; p++) {
                    assertEquals(1, home[p], c + " home v pot " + (p + 1));
                    assertEquals(1, away[p], c + " away v pot " + (p + 1));
                }
            }
            t.discardDraftSchedule();
        }
    }

    @Test
    void officialScheduleIsUefaCompliant() {
        Tournament t = TestData.officialSchedule();
        ValidationReport r = VALIDATOR.validate(t.getSchedule());
        assertTrue(r.isCompliant(), r.getSummary());
        assertEquals(3, r.getRulesChecked().size());
    }

    @Test
    void countryClashIsFlagged() {
        Tournament t = TestData.lockedPots();
        FixtureSchedule s = t.createSchedule();
        s.createFixture(t.findClub("ARS"), t.findClub("CHE"), 1); // two English clubs
        ValidationReport r = new ScheduleValidator(List.of(new CountryProtectionRule())).validate(s);
        assertEquals(1, r.getViolationCount());
        assertEquals("COUNTRY_PROTECTION", r.getViolations().get(0).getViolationType());
    }

    @Test
    void realResultsGiveTheOfficialFinalTable() {
        Tournament t = TestData.officialSchedule();
        TestData.playOfficialResults(t);
        LeagueTable table = t.getLeagueTable();
        List<StandingEntry> rows = table.getEntries();
        assertEquals("Arsenal", rows.get(0).getClub().getName());
        assertEquals(24, rows.get(0).getPoints());
        assertEquals("Manchester City", rows.get(7).getClub().getName());      // 8th on goals scored
        assertEquals("Real Madrid", rows.get(8).getClub().getName());          // 9th
        assertEquals("Benfica", rows.get(23).getClub().getName());             // 24th on goal difference
        assertEquals("Marseille", rows.get(24).getClub().getName());           // 25th
        assertEquals("Kairat", rows.get(35).getClub().getName());
        assertTrue(t.getSchedule().isLeaguePhaseComplete());
    }

    @Test
    void tiersFollowTheBoundaries() {
        Tournament t = TestData.officialSchedule();
        TestData.playOfficialResults(t);
        LeagueTable table = t.getLeagueTable();
        table.partitionTiers();
        assertSame(QualificationTier.DIRECT_R16, table.getEntriesByRank(8, 8).get(0).getTier());
        assertSame(QualificationTier.KNOCKOUT_PLAYOFF, table.getEntriesByRank(9, 9).get(0).getTier());
        assertSame(QualificationTier.KNOCKOUT_PLAYOFF, table.getEntriesByRank(24, 24).get(0).getTier());
        assertSame(QualificationTier.ELIMINATED, table.getEntriesByRank(25, 25).get(0).getTier());
        assertThrows(IllegalStateException.class, () -> table.applyResult(t.getSchedule().getFixtures().get(0).getResult()));
    }

    @Test
    void registrationIsLimitedTo36Clubs() {
        Tournament t = TestData.registeredClubs();
        assertThrows(IllegalStateException.class,
                () -> t.registerClub("Extra FC", t.getClubs().get(0).getAssociation(), 10));
    }
}
