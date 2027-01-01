package com.apexucl.bl.service;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.ValidationReport;

import java.util.LinkedHashMap;
import java.util.Map;

/** UC-05 step 5: every club plays exactly 4 home and 4 away matches. */
public class HomeAwayBalanceRule implements FixtureConstraint {

    public static final int HOME_MATCHES = 4;
    public static final int AWAY_MATCHES = 4;

    @Override
    public void check(FixtureSchedule schedule, ValidationReport report) {
        Map<Club, int[]> tally = new LinkedHashMap<>();
        Map<Club, Fixture> example = new LinkedHashMap<>();
        for (Fixture f : schedule.getFixtures()) {
            tally.computeIfAbsent(f.getHomeClub(), k -> new int[2])[0]++;
            tally.computeIfAbsent(f.getAwayClub(), k -> new int[2])[1]++;
            example.putIfAbsent(f.getHomeClub(), f);
            example.putIfAbsent(f.getAwayClub(), f);
        }
        for (Map.Entry<Club, int[]> e : tally.entrySet()) {
            int home = e.getValue()[0];
            int away = e.getValue()[1];
            if (home != HOME_MATCHES || away != AWAY_MATCHES) {
                report.addViolation("HOME_AWAY_BALANCE",
                        e.getKey().getName() + " has " + home + " home and " + away + " away matches (needs 4 + 4).",
                        example.get(e.getKey()));
            }
        }
    }

    @Override
    public String getName() {
        return "Home/away balance (4 + 4)";
    }
}
