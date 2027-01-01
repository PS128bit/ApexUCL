package com.apexucl.bl.service;

import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.ValidationReport;

/** UC-05 step 3: no club may face an opponent from its own association. */
public class CountryProtectionRule implements FixtureConstraint {

    @Override
    public void check(FixtureSchedule schedule, ValidationReport report) {
        for (Fixture f : schedule.getFixtures()) {
            if (f.getHomeClub().sameAssociationAs(f.getAwayClub())) {
                report.addViolation("COUNTRY_PROTECTION",
                        f.getHomeClub().getName() + " and " + f.getAwayClub().getName() + " are both from "
                                + f.getHomeClub().getAssociation().getName() + ".", f);
            }
        }
    }

    @Override
    public String getName() {
        return "Country protection";
    }
}
