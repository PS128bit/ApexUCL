package com.apexucl.ui;

import com.apexucl.bl.AppServices;
import com.apexucl.bl.controller.DemoController;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Presentation helpers: load the real 2025/26 season quickly, replay real results,
 * simulate the rest, or start over. Everything still runs through the controllers.
 */
final class DemoToolsView extends ModuleView {

    private final ComboBox<Integer> realUpTo = new ComboBox<>();
    private final ComboBox<Integer> simUpTo = new ComboBox<>();

    DemoToolsView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "Shortcuts for the demo. Data: UEFA Champions League 2025/26 league phase (clubs, dates and real results)";
    }

    private DemoController ctl() {
        return app().demo();
    }

    @Override
    protected Node build() {
        List<Integer> mds = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            mds.add(i);
        }
        realUpTo.setItems(FXCollections.observableArrayList(mds));
        realUpTo.setValue(7);
        simUpTo.setItems(FXCollections.observableArrayList(mds));
        simUpTo.setValue(8);

        VBox clubs = Ui.card("1 · Clubs", "Registers the 36 clubs of the 2025/26 league phase with their coefficients, "
                + "stadiums and sample squads. Leave Kairat out to show UC-02 live.",
                Ui.primary("Register all 36 clubs", () -> registerClubs(false)),
                Ui.secondary("Register 35 (Kairat left for live demo)", () -> registerClubs(true)),
                Ui.secondary("Add sample squads to clubs without players", this::addSquads));
        VBox fixtures = Ui.card("2 · Official schedule", "After the pots are locked, builds the real 144 fixtures with "
                + "their 2025/26 dates as a draft. Audit and approve it on the Fixtures screen.",
                Ui.primary("Import official 2025/26 fixtures", this::importFixtures));
        VBox results = Ui.card("3 · Results", "Replays the real scores through the matchday console, so the Observer "
                + "updates the table exactly as in live use.",
                Ui.row(8, Ui.fieldLabel("Up to matchday"), realUpTo),
                Ui.primary("Apply real results", this::applyReal),
                Ui.row(8, Ui.fieldLabel("Up to matchday"), simUpTo),
                Ui.secondary("Simulate remaining results", this::simulate));
        VBox knockout = Ui.card("4 · Knockouts", "Plays every open leg of the current knockout round with random "
                + "scores (level ties go to extra time or penalties).",
                Ui.primary("Simulate current knockout round", this::simulateRound));
        VBox reset = Ui.card("5 · Start over", "Deletes clubs, fixtures, results and knockouts. User accounts, "
                + "associations and tie-breaker rules stay.",
                Ui.danger("Reset the season", this::resetSeason),
                Ui.secondary("Unlock all user accounts", this::unlockUsers));
        for (VBox card : List.of(clubs, fixtures, results, knockout, reset)) {
            card.setPrefWidth(340);
        }
        FlowPane grid = new FlowPane(16, 16, clubs, fixtures, results, knockout, reset);
        return Ui.page(Ui.banner("These tools are for the presentation and are not part of the 12 use cases. "
                + "Real 2025/26 data source: UEFA.com.", "banner-info"), grid);
    }

    @Override
    void refresh() {
        // the buttons always reflect the current tournament through the controllers
    }

    private void registerClubs(boolean leaveOne) {
        Ui.runTask("Registering clubs...", () -> ctl().registerSampleClubs(leaveOne),
                n -> Ui.info("Clubs registered", n + " club(s) added. Next: Seeding Pots."));
    }

    private void addSquads() {
        Ui.runTask("Adding squads...", () -> ctl().addSampleSquads(), n -> Ui.info("Squads added", n + " player(s) added."));
    }

    private void importFixtures() {
        ctl().importOfficialFixtures();
        Ui.info("Official fixtures imported", "The 144 real fixtures are loaded as a draft. Open Compliance Audit to "
                + "check them and Fixtures to approve.");
        shell().show(com.apexucl.bl.domain.AppModule.FIXTURES);
    }

    private void applyReal() {
        int md = realUpTo.getValue();
        Ui.runTask("Replaying real results up to matchday " + md + "...", () -> ctl().applyOfficialResults(md, null),
                n -> {
                    Ui.info("Real results applied", n + " result(s) confirmed. The table is up to date.");
                    shell().refreshHeader();
                });
    }

    private void simulate() {
        int md = simUpTo.getValue();
        Ui.runTask("Simulating results up to matchday " + md + "...", () -> ctl().simulateResults(md, null),
                n -> Ui.info("Results simulated", n + " result(s) confirmed."));
    }

    private void simulateRound() {
        Ui.runTask("Simulating the knockout round...", () -> ctl().simulateKnockoutRound(), n -> {
            Ui.info("Knockout round simulated", n + " leg(s) played.");
            shell().refreshHeader();
        });
    }

    private void resetSeason() {
        if (Ui.confirm("Reset the whole season?", "All clubs, fixtures, results, cards and knockout ties are deleted "
                + "from the database. This cannot be undone.", "Reset season")) {
            Ui.runTask("Resetting...", () -> {
                ctl().resetSeason();
                AppServices.get().reload();
                return null;
            }, v -> {
                shell().rebuildAll();
                Ui.info("Season reset", "The database is back to an empty 2025/26 season.");
            });
        }
    }

    private void unlockUsers() {
        app().auth().unlockAllAccounts();
        Ui.info("Accounts unlocked", "Every account can sign in again.");
    }
}
