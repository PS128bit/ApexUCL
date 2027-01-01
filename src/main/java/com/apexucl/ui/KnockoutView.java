package com.apexucl.ui;

import com.apexucl.bl.controller.KnockoutController;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutLeg;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.StandingEntry;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.util.List;

/** UC-11 Seed Knockout Play-off Pairings: seeded 9-16 against unseeded 17-24 over two legs. */
final class KnockoutView extends ModuleView {

    private final Label status = Ui.banner("", "banner-info");
    private final VBox notes = new VBox(6);
    private final Button generate = Ui.primary("Generate Knockout Play-off Pairings", this::generate);
    private final Button confirm = Ui.success("Confirm Pairings", this::confirmPairings);
    private final Button record = Ui.secondary("Record Leg Result", this::recordLeg);
    private final TableView<KnockoutTie> ties = new TableView<>();

    KnockoutView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-11 · 9 v 24, 10 v 23 ... 16 v 17; the unseeded club hosts leg 1, the seeded club hosts leg 2";
    }

    private KnockoutController ctl() {
        return app().knockout();
    }

    @Override
    protected Node build() {
        ties.getColumns().add(Ui.col("Tie", KnockoutTie::getTieId, 90));
        ties.getColumns().add(Ui.clubCol("Seeded (rank)", KnockoutTie::getSeededClub, t -> withRank(t.getSeededClub()), 230));
        ties.getColumns().add(Ui.clubCol("Unseeded (rank)", KnockoutTie::getUnseededClub, t -> withRank(t.getUnseededClub()), 230));
        ties.getColumns().add(Ui.col("Leg 1", t -> legLabel(t, 1), 230));
        ties.getColumns().add(Ui.col("Leg 2", t -> legLabel(t, 2), 230));
        ties.getColumns().add(Ui.col("Aggregate", KnockoutTie::getAggregateLabel, 80));
        ties.getColumns().add(Ui.col("Through", t -> t.getAggregateWinner() == null ? (t.needsDecider() ? "ET / penalties?" : "-")
                : t.getAggregateWinner().getName() + decider(t), 200));
        ties.setPrefHeight(8 * 32 + 40);
        ties.setPlaceholder(new Label("No pairings yet."));
        ties.setRowFactory(t -> {
            TableRow<KnockoutTie> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    Ui.attempt(this::recordLeg);
                }
            });
            return row;
        });
        VBox top = Ui.card(null, null, Ui.row(10, generate, confirm, Ui.grow(), record), status, notes);
        VBox table = Ui.card("Play-off ties", "Double-click a confirmed tie to enter its next leg.", ties);
        return Ui.page(top, table);
    }

    @Override
    void refresh() {
        boolean tableFinal = ctl().isTableFinal();
        List<KnockoutTie> confirmed = ctl().getPlayoffTies();
        List<KnockoutTie> draft = ctl().getDraftTies();
        generate.setDisable(!tableFinal || !confirmed.isEmpty());
        confirm.setDisable(draft.isEmpty() || !confirmed.isEmpty());
        record.setDisable(confirmed.isEmpty());
        if (!tableFinal) {
            setStatus("Partition the final league table first (UC-10).", "banner-warning");
        } else if (!confirmed.isEmpty()) {
            long decided = confirmed.stream().filter(KnockoutTie::isDecided).count();
            setStatus(decided + " of 8 play-off ties decided." + (decided == 8 ? " Next: build the Round of 16 bracket." : ""),
                    decided == 8 ? "banner-success" : "banner-info");
        } else if (!draft.isEmpty()) {
            setStatus("Draft pairings below. Confirm them to save the 16 play-off matches.", "banner-info");
        } else {
            setStatus("The table is final. Generate the play-off pairings.", "banner-info");
        }
        notes.getChildren().clear();
        for (String n : ctl().getPairingNotes()) {
            notes.getChildren().add(Ui.banner(n, "banner-warning"));
        }
        ties.setItems(FXCollections.observableArrayList(confirmed.isEmpty() ? draft : confirmed));
        ties.refresh();
    }

    private void generate() {
        ctl().generatePlayoffPairings();
        refresh();
    }

    private void confirmPairings() {
        int n = ctl().confirmPairings();
        refresh();
        shell().refreshHeader();
        Ui.info("Play-off pairings confirmed", n + " two-legged ties (" + (n * 2) + " matches) are saved.");
    }

    private void recordLeg() {
        KnockoutTie t = ties.getSelectionModel().getSelectedItem();
        if (t == null || !t.isConfirmed()) {
            throw new IllegalArgumentException("Select a confirmed tie first.");
        }
        TieDialogs.recordNextLeg(t);
        refresh();
    }

    private void setStatus(String text, String variant) {
        status.setText(text);
        status.getStyleClass().setAll("label", "banner", variant);
    }

    private String withRank(Club c) {
        if (c == null) {
            return "TBD";
        }
        StandingEntry e = app().tournament().getLeagueTable().getEntry(c);
        return c.getName() + (e == null ? "" : "  (" + e.getRank() + ")");
    }

    static String legLabel(KnockoutTie t, int legNumber) {
        if (t.getLegs().size() < legNumber) {
            return "-";
        }
        KnockoutLeg leg = t.getLeg(legNumber);
        String host = leg.getHomeClub() == null ? "TBD" : leg.getHomeClub().getClubId();
        return leg.isPlayed()
                ? leg.getHomeClub().getClubId() + " " + leg.getHomeGoals() + " - " + leg.getAwayGoals() + " " + leg.getAwayClub().getClubId()
                : "at " + host + ", " + Ui.dateTime(leg.getKickOff());
    }

    static String decider(KnockoutTie t) {
        if (KnockoutTie.DECIDED_BY_PENALTIES.equals(t.getDecidedBy())) {
            return " (pens)";
        }
        if (KnockoutTie.DECIDED_BY_EXTRA_TIME.equals(t.getDecidedBy())) {
            return " (aet)";
        }
        return "";
    }
}
