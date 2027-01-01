package com.apexucl.ui;

import com.apexucl.bl.domain.AppModule;
import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.Tournament;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Overview of the season: key numbers, the workflow checklist and the table leaders. */
final class DashboardView extends ModuleView {

    private final FlowPane kpis = new FlowPane(14, 14);
    private final VBox steps = new VBox(8);
    private final VBox leaders = new VBox(6);

    DashboardView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return app().auth().getCurrentUser().getDashboardTitle() + " - UEFA Champions League "
                + app().tournament().getSeason();
    }

    @Override
    protected Node build() {
        VBox stepsCard = Ui.card("Season workflow", "Each step unlocks the next one. Click a step to open it.", steps);
        VBox leadersCard = Ui.card("League phase leaders", null, leaders);
        stepsCard.setPrefWidth(560);
        HBox.setHgrow(leadersCard, Priority.ALWAYS);
        return Ui.page(kpis, Ui.row(16, stepsCard, leadersCard));
    }

    @Override
    void refresh() {
        Tournament t = app().tournament();
        FixtureSchedule s = t.getSchedule();
        LeagueTable table = t.getLeagueTable();
        Bracket b = t.getBracket();
        int completed = s == null ? 0 : s.countCompleted();

        kpis.getChildren().setAll(
                kpi(t.getClubs().size() + " / 36", "Clubs registered"),
                kpi(t.arePotsLocked() ? "Locked" : (t.getPots().isEmpty() ? "Not drawn" : "Draft"), "Seeding pots"),
                kpi(s == null ? "0 / 144" : s.getTotalFixtures() + " / 144", s != null && s.isApproved()
                        ? "Fixtures (approved)" : "Fixtures (draft)"),
                kpi(completed + " / 144", "Results confirmed"),
                kpi(String.valueOf(t.getPlayoffTies().size()), "Play-off ties"),
                kpi(b == null ? "-" : (b.getChampion() != null ? b.getChampion().getName() : (b.isLocked() ? "Locked" : "Draft")),
                        b != null && b.getChampion() != null ? "Champion" : "R16 bracket"));

        steps.getChildren().setAll(
                step("UC-02", "Register the 36 clubs and their coefficients", t.getClubs().size() == 36, AppModule.CLUBS),
                step("UC-03", "Generate and lock the four seeding pots", t.arePotsLocked(), AppModule.POTS),
                step("UC-04", "Generate and approve the 144 fixtures", s != null && s.isApproved(), AppModule.FIXTURES),
                step("UC-05", "Run the UEFA compliance audit", app().fixtures().getLastReport() != null
                        && app().fixtures().getLastReport().isCompliant(), AppModule.COMPLIANCE),
                step("UC-07", "Record all 144 results", s != null && s.isLeaguePhaseComplete(), AppModule.MATCHDAY),
                step("UC-10", "Partition the table into qualification tiers", table != null && table.isFinal(), AppModule.STANDINGS),
                step("UC-11", "Seed and confirm the knockout play-offs", !t.getPlayoffTies().isEmpty(), AppModule.KNOCKOUT),
                step("UC-12", "Build and lock the Round of 16 bracket", b != null && b.isLocked(), AppModule.BRACKET));

        leaders.getChildren().clear();
        if (table == null || table.getEntries().isEmpty()) {
            leaders.getChildren().add(Ui.hint("The table opens once the seeding pots are locked."));
        } else {
            for (StandingEntry e : table.getEntriesByRank(1, 8)) {
                Label rank = Ui.label(String.valueOf(e.getRank()), "kpi-label");
                rank.setMinWidth(24);
                Node club = ClubBadge.withName(e.getClub(), 24, e.getClub().getName(), "user-name");
                Label pts = Ui.label(e.getPoints() + " pts", "chip");
                HBox row = Ui.row(10, rank, club, Ui.grow(),
                        Ui.label(e.getPlayed() + " played  ·  GD " + signed(e.getGoalDifference()), "hint"), pts);
                leaders.getChildren().add(row);
            }
        }
    }

    private static VBox kpi(String value, String label) {
        VBox box = new VBox(4, Ui.label(value, "kpi-value"), Ui.label(label, "kpi-label"));
        box.getStyleClass().addAll("card", "kpi");
        return box;
    }

    private Node step(String uc, String text, boolean done, AppModule module) {
        Label mark = Ui.label(done ? "✓" : "○", done ? "step-done" : "step-todo");
        mark.setMinWidth(20);
        Label code = Ui.chip(uc, done ? "chip-success" : "chip-muted");
        Label desc = new Label(text);
        HBox row = Ui.row(10, mark, code, desc, Ui.grow());
        if (shell().canOpen(module)) {
            Button open = Ui.button("Open", "btn-link", () -> shell().show(module));
            row.getChildren().add(open);
        }
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    static String signed(int n) {
        return n > 0 ? "+" + n : String.valueOf(n);
    }
}
