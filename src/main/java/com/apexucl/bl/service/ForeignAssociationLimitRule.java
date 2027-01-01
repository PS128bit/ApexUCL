package com.apexucl.bl.service;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.ValidationReport;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** UC-05 step 4: a club faces at most two opponents from any single foreign association. */
public class ForeignAssociationLimitRule implements FixtureConstraint {

    public static final int MAX_OPPONENTS_PER_ASSOCIATION = 2;

    @Override
    public void check(FixtureSchedule schedule, ValidationReport report) {
        Map<Club, Map<String, Integer>> counts = new LinkedHashMap<>();
        Map<Club, Map<String, Fixture>> lastFixture = new HashMap<>();
        for (Fixture f : schedule.getFixtures()) {
            count(counts, lastFixture, f.getHomeClub(), f.getAwayClub(), f);
            count(counts, lastFixture, f.getAwayClub(), f.getHomeClub(), f);
        }
        for (Map.Entry<Club, Map<String, Integer>> e : counts.entrySet()) {
            for (Map.Entry<String, Integer> a : e.getValue().entrySet()) {
                if (a.getValue() > MAX_OPPONENTS_PER_ASSOCIATION) {
                    report.addViolation("FOREIGN_ASSOCIATION_LIMIT",
                            e.getKey().getName() + " faces " + a.getValue() + " clubs from " + a.getKey()
                                    + " (maximum " + MAX_OPPONENTS_PER_ASSOCIATION + ").",
                            lastFixture.get(e.getKey()).get(a.getKey()));
                }
            }
        }
    }

    private static void count(Map<Club, Map<String, Integer>> counts, Map<Club, Map<String, Fixture>> last,
                              Club club, Club opponent, Fixture f) {
        String code = opponent.getAssociation().getCode();
        counts.computeIfAbsent(club, k -> new LinkedHashMap<>()).merge(code, 1, Integer::sum);
        last.computeIfAbsent(club, k -> new HashMap<>()).put(code, f);
    }

    @Override
    public String getName() {
        return "Foreign association limit (max 2)";
    }
}
