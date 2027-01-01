package com.apexucl.ui;

import com.apexucl.bl.controller.StandingsController;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.QualificationTier;
import com.apexucl.bl.domain.StandingEntry;
import com.apexucl.bl.domain.TieBreakerRule;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** UC-08 Recalculate Dynamic 36-Team Standings and UC-10 Partition Standings into Qualification Tiers. */
final class StandingsView extends ModuleView {

    private final TableView<StandingEntry> table = new TableView<>();
    private final Label status = Ui.banner("", "banner-info");
    private final VBox rules = new VBox(6);
    private final Button recalc = Ui.primary("Recalculate Table", this::recalculate);
    private final Button partition = Ui.success("Partition Qualification Tiers", this::partition);

    StandingsView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-08 / UC-10 · Win 3, draw 1. Ranks 1-8 Round of 16, 9-24 play-offs, 25-36 eliminated";
    }

    private StandingsController ctl() {
        return app().standings();
    }

    @Override
    protected Node build() {
        table.getColumns().add(Ui.num("#", StandingEntry::getRank, 42));
        table.getColumns().add(Ui.clubCol("Club", StandingEntry::getClub, 220));
        table.getColumns().add(Ui.num("P", StandingEntry::getPlayed, 40));
        table.getColumns().add(Ui.num("W", StandingEntry::getWins, 40));
        table.getColumns().add(Ui.num("D", StandingEntry::getDraws, 40));
        table.getColumns().add(Ui.num("L", StandingEntry::getLosses, 40));
        table.getColumns().add(Ui.num("GF", StandingEntry::getGoalsFor, 45));
        table.getColumns().add(Ui.num("GA", StandingEntry::getGoalsAgainst, 45));
        table.getColumns().add(Ui.col("GD", e -> DashboardView.signed(e.getGoalDifference()), 50));
        TableColumn<StandingEntry, Number> pts = Ui.num("Pts", StandingEntry::getPoints, 50);
        pts.setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");
        table.getColumns().add(pts);
        table.getColumns().add(Ui.num("Away G", StandingEntry::getAwayGoals, 62));
        table.getColumns().add(Ui.num("Away W", StandingEntry::getAwayWins, 62));
        table.getColumns().add(Ui.col("Coeff.", e -> Ui.coefficient(e.getClub().getCoefficient()), 72));
        TableColumn<StandingEntry, String> tier = Ui.col("Qualification", e -> e.getTier() == null ? "" : e.getTier().name(), 130);
        tier.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(null);
                if (!empty && item != null && !item.isEmpty()) {
                    QualificationTier t = QualificationTier.valueOf(item);
                    Label badge = Ui.label(t.getBadge(), "badge");   // text badge works even without colour (ext 2a)
                    badge.getStyleClass().add(badgeClass(t));
                    setGraphic(badge);
                }
            }
        });
        table.getColumns().add(tier);
        table.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(StandingEntry e, boolean empty) {
                super.updateItem(e, empty);
                getStyleClass().removeAll("tier-direct", "tier-playoff", "tier-out", "zone-edge");
                if (empty || e == null) {
                    return;
                }
                QualificationTier zone = e.getTier() != null ? e.getTier() : QualificationTier.forRank(Math.max(1, e.getRank()));
                if (e.getTier() != null) {
                    getStyleClass().add(rowClass(zone));
                }
                if (e.getRank() == 8 || e.getRank() == 24) {
                    getStyleClass().add("zone-edge"); // boundary 8/9 and 24/25
                }
            }
        });
        table.setPrefHeight(36 * 32 + 40);
        table.setPlaceholder(new Label("The table opens once the seeding pots are locked."));
        VBox tableCard = Ui.card(null, null, Ui.row(10, recalc, partition), status, table);
        HBox.setHgrow(tableCard, Priority.ALWAYS);

        VBox legend = Ui.card("Tie-breaker order", "Applied by the Strategy pattern when clubs are level on points.", rules,
                Ui.label("Zones", "field-label"),
                Ui.row(6, badge(QualificationTier.DIRECT_R16), Ui.hint("Ranks 1-8")),
                Ui.row(6, badge(QualificationTier.KNOCKOUT_PLAYOFF), Ui.hint("Ranks 9-24")),
                Ui.row(6, badge(QualificationTier.ELIMINATED), Ui.hint("Ranks 25-36")));
        legend.setPrefWidth(280);
        legend.setMinWidth(260);
        return Ui.page(Ui.row(16, tableCard, legend));
    }

    @Override
    void refresh() {
        LeagueTable t = ctl().getTable();
        List<StandingEntry> entries = t == null ? List.of() : t.getEntries();
        table.setItems(FXCollections.observableArrayList(entries));
        table.refresh();
        int done = ctl().getCompletedFixtures();
        boolean finalTable = t != null && t.isFinal();
        partition.setDisable(finalTable || done < 144);
        recalc.setDisable(entries.isEmpty() || !app().tournament().getPlayoffTies().isEmpty());
        if (finalTable) {
            status.setText("Final league phase table - qualification tiers assigned.");
            status.getStyleClass().setAll("label", "banner", "banner-success");
        } else {
            status.setText(done + " of 144 results confirmed. Sorted with " + ctl().getStrategyName()
                    + (t != null && t.getLastUpdated() != null ? ", last updated " + Ui.dateTime(t.getLastUpdated()) : "") + ".");
            status.getStyleClass().setAll("label", "banner", "banner-info");
        }
        rules.getChildren().clear();
        for (TieBreakerRule r : ctl().getTieBreakerRules()) {
            rules.getChildren().add(new Label(r.toString()));
        }
    }

    private void recalculate() {
        ctl().recalculateTable();
        refresh();
    }

    private void partition() {
        ctl().partitionQualificationTiers();
        refresh();
        Ui.info("Qualification tiers assigned", "Ranks 1-8 go straight to the Round of 16, ranks 9-24 enter the "
                + "knockout play-offs and ranks 25-36 are eliminated.");
    }

    private static Label badge(QualificationTier t) {
        Label l = Ui.label(t.getBadge(), "badge");
        l.getStyleClass().add(badgeClass(t));
        return l;
    }

    private static String badgeClass(QualificationTier t) {
        return switch (t) {
            case DIRECT_R16 -> "badge-direct";
            case KNOCKOUT_PLAYOFF -> "badge-playoff";
            case ELIMINATED -> "badge-out";
        };
    }

    private static String rowClass(QualificationTier t) {
        return switch (t) {
            case DIRECT_R16 -> "tier-direct";
            case KNOCKOUT_PLAYOFF -> "tier-playoff";
            case ELIMINATED -> "tier-out";
        };
    }
}
