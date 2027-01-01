package com.apexucl.bl;

import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.CardType;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.EventType;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.MatchOfficial;
import com.apexucl.bl.domain.MatchResult;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.TournamentAdmin;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.UserAccount;
import com.apexucl.bl.domain.UserRole;
import com.apexucl.bl.service.KnockoutTieFactory;
import com.apexucl.bl.service.PasswordHasher;
import com.apexucl.bl.service.SeasonCalendar;
import com.apexucl.bl.service.StandardTieFactory;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-01, UC-06, UC-07, UC-09, UC-11 and UC-12 rules in the domain classes. */
class DomainRulesTest {

    @Test
    void accountLocksAfterThreeFailures() {
        PasswordHasher hasher = new PasswordHasher();
        UserAccount admin = new TournamentAdmin("admin", "Admin", hasher.hash("admin123"), 0, false, "UEFA");
        assertTrue(admin.verifyPassword(hasher.hash("admin123")));
        assertFalse(admin.verifyPassword(hasher.hash("wrong")));
        admin.recordFailedAttempt();
        admin.recordFailedAttempt();
        assertFalse(admin.isLocked());
        admin.recordFailedAttempt();
        assertTrue(admin.isLocked());
    }

    @Test
    void eachAccountTypeDecidesItsOwnDashboard() {
        List<UserAccount> users = List.of(
                new TournamentAdmin("a", "A", "h", 0, false, "UEFA"),
                new MatchOfficial("o", "O", "h", 0, false, "Delegate"));
        assertSame(UserRole.ADMIN, users.get(0).getRole());
        assertSame(UserRole.OFFICIAL, users.get(1).getRole());
        assertTrue(users.get(0).getPermittedModules().size() > users.get(1).getPermittedModules().size());
    }

    @Test
    void fortyEightHourRuleDetectsClashes() {
        Tournament t = TestData.officialSchedule();
        Club ajax = t.findClub("AJA"); // MD7 Villarreal v Ajax, 20 Jan 2026 21:00
        assertTrue(ajax.hasMatchWithin(LocalDateTime.of(2026, 1, 21, 21, 0), 48));
        assertFalse(ajax.hasMatchWithin(LocalDateTime.of(2026, 1, 24, 21, 0), 48));
    }

    @Test
    void resultValidatesGoalsAndEvents() {
        Tournament t = TestData.officialSchedule();
        Fixture f = t.getSchedule().findFixture("MD1-01"); // Athletic Bilbao v Arsenal
        assertThrows(IllegalArgumentException.class, () -> f.createResult(-1, 0));
        MatchResult r = f.createResult(0, 2);
        Player saka = t.findClub("ARS").getSquad().get(5);
        r.addEvent(44, EventType.GOAL, saka);
        r.addEvent(87, EventType.GOAL, saka);
        assertThrows(IllegalArgumentException.class, () -> r.addEvent(90, EventType.GOAL, saka));
        Player kane = t.findClub("BAY").getSquad().get(6);
        assertThrows(IllegalArgumentException.class, () -> r.addEvent(10, EventType.GOAL, kane));
        r.finalise();
        assertTrue(f.hasFinalResult());
    }

    @Test
    void threeYellowsOrOneRedSuspendForTheNextMatchday() {
        Tournament t = TestData.officialSchedule();
        Club ars = t.findClub("ARS");
        Player rice = ars.getSquad().get(3);
        List<Fixture> games = ars.getFixtures().stream()
                .sorted((a, b) -> Integer.compare(a.getMatchday(), b.getMatchday())).toList();
        for (int i = 0; i < 3; i++) {
            var card = rice.addCard(CardType.YELLOW, 30, games.get(i));
            boolean ban = rice.reachesSuspensionThreshold(card);
            assertEquals(i == 2, ban);
            if (ban) {
                rice.suspend(card);
            }
        }
        assertTrue(rice.isSuspendedFor(4));
        assertFalse(rice.isSuspendedFor(5));

        Player saliba = ars.getSquad().get(1);
        var red = saliba.addCard(CardType.RED, 70, games.get(4));
        assertTrue(saliba.reachesSuspensionThreshold(red));
        saliba.suspend(red);
        assertTrue(saliba.isSuspendedFor(6));
        Player bayern = t.findClub("BAY").getSquad().get(0);
        assertThrows(IllegalArgumentException.class, () -> bayern.addCard(CardType.YELLOW, 10, games.get(0)));
    }

    @Test
    void factoryCreatesTwoLeggedTiesAndASingleMatchFinal() {
        Tournament t = TestData.registeredClubs();
        KnockoutTieFactory factory = new StandardTieFactory(new SeasonCalendar());
        KnockoutTie playoff = factory.createTie(t.findClub("RMA"), t.findClub("SLB"), KnockoutStage.PLAYOFF);
        KnockoutTie fin = factory.createTie(null, null, KnockoutStage.FINAL);
        assertEquals(2, playoff.getLegCount());
        assertEquals(1, fin.getLegCount());
        assertSame(t.findClub("SLB"), playoff.getLeg(1).getHomeClub()); // unseeded hosts leg 1
        assertSame(t.findClub("RMA"), playoff.getLeg(2).getHomeClub()); // seeded hosts leg 2
    }

    @Test
    void aggregateThenPenaltiesDecideATie() {
        Tournament t = TestData.registeredClubs();
        KnockoutTie tie = new StandardTieFactory(new SeasonCalendar())
                .createTie(t.findClub("INT"), t.findClub("BOD"), KnockoutStage.PLAYOFF);
        assertThrows(IllegalStateException.class, () -> tie.recordLeg(2, 1, 0));
        tie.recordLeg(1, 2, 1); // Bodo/Glimt 2-1 Inter
        tie.recordLeg(2, 1, 0); // Inter 1-0 Bodo/Glimt -> 2-2 on aggregate
        assertNull(tie.getAggregateWinner());
        assertTrue(tie.needsDecider());
        tie.resolveDecider(t.findClub("BOD"), KnockoutTie.DECIDED_BY_PENALTIES);
        assertSame(t.findClub("BOD"), tie.getAggregateWinner());
    }

    @Test
    void bracketWinnersMoveAlongFixedPaths() {
        assertEquals(9, Bracket.nextSlot(1));
        assertEquals(9, Bracket.nextSlot(2));
        assertEquals(12, Bracket.nextSlot(8));
        assertEquals(13, Bracket.nextSlot(10));
        assertEquals(14, Bracket.nextSlot(11));
        assertEquals(15, Bracket.nextSlot(14));

        Tournament t = TestData.registeredClubs();
        StandardTieFactory factory = new StandardTieFactory(new SeasonCalendar());
        Bracket b = new Bracket("B", LocalDateTime.now(), false);
        b.placeTie(1, factory.createTie(t.findClub("ARS"), t.findClub("B04"), KnockoutStage.R16));
        b.placeTie(2, factory.createTie(t.findClub("MCI"), t.findClub("SLB"), KnockoutStage.R16));
        b.placeTie(9, factory.createTie(null, null, KnockoutStage.QF));
        KnockoutTie first = b.getTie(1);
        first.recordLeg(1, 0, 1);
        first.recordLeg(2, 2, 0); // Arsenal 3-0 on aggregate
        b.advanceWinners();
        assertSame(t.findClub("ARS"), b.getTie(9).getSeededClub());
        assertNull(b.getTie(9).getUnseededClub());
    }
}
