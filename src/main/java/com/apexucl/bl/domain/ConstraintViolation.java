package com.apexucl.bl.domain;

/** One broken UEFA scheduling rule, flagged against a fixture (UC-05). */
public class ConstraintViolation {

    private final String violationType;
    private final String description;
    private final Fixture fixture;

    public ConstraintViolation(String violationType, String description, Fixture fixture) {
        this.violationType = violationType;
        this.description = description;
        this.fixture = fixture;
    }

    public String getViolationType() { return violationType; }
    public String getDescription() { return description; }
    public Fixture getFixture() { return fixture; }
}
