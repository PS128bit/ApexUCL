package com.apexucl.ui;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.SeedingPot;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/** UC-03 Assign Clubs to Seeding Pots: four pots of nine, sorted by coefficient. */
final class PotsView extends ModuleView {

    private final HBox potColumns = new HBox(14);
    private final VBox notes = new VBox(6);
    private final Label status = Ui.banner("", "banner-info");
    private final Button generate = Ui.primary("Generate Seeding Pots", this::generate);
    private final Button lock = Ui.success("Lock Pot Allocations", this::lock);

    PotsView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-03 · Title holder to Pot 1, then the other 35 clubs in descending coefficient order, nine per pot";
    }

    @Override
    protected Node build() {
        VBox actions = Ui.card(null, null, Ui.row(10, generate, lock, Ui.grow(),
                Ui.hint("Ties on the coefficient at a pot boundary are settled by an automated draw.")), status, notes);
        return Ui.page(actions, potColumns);
    }

    @Override
    void refresh() {
        List<SeedingPot> pots = app().clubs().getPots();
        boolean locked = app().clubs().arePotsLocked();
        int clubs = app().clubs().getRegisteredCount();
        generate.setDisable(locked || clubs != 36);
        lock.setDisable(locked || pots.isEmpty());
        if (locked) {
            status.setText("Pot allocations are locked and saved. Next: generate the fixtures.");
            status.getStyleClass().setAll("label", "banner", "banner-success");
        } else if (clubs != 36) {
            status.setText("Exactly 36 clubs are needed - " + clubs + " are registered.");
            status.getStyleClass().setAll("label", "banner", "banner-warning");
        } else if (pots.isEmpty()) {
            status.setText("36 clubs registered. Generate the pots to preview the seeding.");
            status.getStyleClass().setAll("label", "banner", "banner-info");
        } else {
            status.setText("Draft pots shown below. Review them and lock the allocations.");
            status.getStyleClass().setAll("label", "banner", "banner-info");
        }
        notes.getChildren().clear();
        for (String n : app().clubs().getSeedingNotes()) {
            notes.getChildren().add(Ui.banner(n, "banner-warning"));
        }
        potColumns.getChildren().clear();
        for (SeedingPot pot : pots) {
            VBox col = new VBox(6);
            col.getStyleClass().add("pot-column");
            Label header = Ui.label("Pot " + pot.getPotNumber() + (pot.isLocked() ? "  ·  locked" : ""), "pot-header");
            header.setMaxWidth(Double.MAX_VALUE);
            col.getChildren().add(header);
            int slot = 1;
            for (Club c : pot.getClubs()) {
                Label n = Ui.label(slot++ + ".  " + c.getName() + (c.isTitleHolder() ? "  ★" : ""), "pot-club");
                n.setMinWidth(0);                      // long names shrink with "..." instead of pushing the numbers out
                n.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(n, Priority.ALWAYS);
                Label code = Ui.label(c.getAssociation().getCode(), "pot-code");
                code.setMinWidth(Region.USE_PREF_SIZE); // never wraps ("FR / A")
                Label coeff = Ui.label(Ui.coefficient(c.getCoefficient()), "mono");
                coeff.setMinWidth(Region.USE_PREF_SIZE);
                HBox row = Ui.row(8, ClubBadge.of(c, 24), n, code, coeff);
                row.getStyleClass().add("pot-row");
                if (c.isTitleHolder()) {
                    row.getStyleClass().add("pot-row-holder");
                }
                Tooltip.install(row, new Tooltip(c.getName() + " (" + c.getAssociation().getName() + ") - coefficient "
                        + Ui.coefficient(c.getCoefficient()) + (c.isTitleHolder() ? " - title holder" : "")));
                col.getChildren().add(row);
            }
            col.setMinWidth(0);
            HBox.setHgrow(col, Priority.ALWAYS);
            potColumns.getChildren().add(col);
        }
    }

    private void generate() {
        app().clubs().generateSeedingPots();
        refresh();
    }

    private void lock() {
        if (Ui.confirm("Lock the pot allocations?", "After locking, the 36 clubs and their pots cannot change.", "Lock pots")) {
            app().clubs().lockPotAllocations();
            refresh();
            shell().refreshHeader();
        }
    }
}
