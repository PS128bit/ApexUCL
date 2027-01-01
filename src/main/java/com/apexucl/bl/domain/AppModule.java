package com.apexucl.bl.domain;

/**
 * The functional areas of the desktop console. Each UserAccount subclass
 * decides which modules it may open (polymorphism instead of role checks).
 */
public enum AppModule {
    DASHBOARD("Dashboard"),
    CLUBS("Clubs & Coefficients"),
    POTS("Seeding Pots"),
    FIXTURES("Fixtures"),
    COMPLIANCE("Compliance Audit"),
    MATCHDAY("Matchday Console"),
    DISCIPLINE("Discipline"),
    STANDINGS("League Table"),
    KNOCKOUT("Knockout Play-offs"),
    BRACKET("Round of 16 Bracket"),
    DEMO_TOOLS("Demo Tools");

    private final String title;

    AppModule(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
