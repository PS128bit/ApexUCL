package com.apexucl.bl.domain;

/** Knockout rounds (D5 enumeration). */
public enum KnockoutStage {
    PLAYOFF("Knockout play-off"),
    R16("Round of 16"),
    QF("Quarter-final"),
    SF("Semi-final"),
    FINAL("Final");

    private final String label;

    KnockoutStage(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
