package com.apexucl.ui;

import com.apexucl.bl.AppServices;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutLeg;
import com.apexucl.bl.domain.KnockoutTie;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.Optional;

/** Dialogs for entering knockout leg scores and extra time / penalty decisions (UC-12 extension 3a). */
final class TieDialogs {

    private TieDialogs() {
    }

    /** Enter the next unplayed leg; asks for the decider when the tie is level afterwards. Returns true when saved. */
    static boolean recordNextLeg(KnockoutTie tie) {
        if (!tie.hasBothClubs()) {
            throw new IllegalStateException("Both clubs of this tie are not known yet.");
        }
        if (tie.needsDecider()) {
            return decide(tie);
        }
        if (tie.isDecided()) {
            throw new IllegalStateException(tie.getAggregateWinner().getName() + " already won this tie.");
        }
        KnockoutLeg leg = tie.getLegs().stream().filter(l -> !l.isPlayed()).findFirst()
                .orElseThrow(() -> new IllegalStateException("All legs are played."));
        TextField home = Ui.textField("0");
        TextField away = Ui.textField("0");
        Label error = Ui.label("", "error-text");
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        g.add(Ui.hint((tie.getLegCount() > 1 ? "Leg " + leg.getLegNumber() + " of 2" : "Single match") + "  ·  "
                + Ui.dateTime(leg.getKickOff())), 0, 0, 2, 1);
        g.add(Ui.field(leg.getHomeClub().getName() + " (home)", home), 0, 1);
        g.add(Ui.field(leg.getAwayClub().getName() + " (away)", away), 1, 1);
        g.add(error, 0, 2, 2, 1);
        Dialog<ButtonType> d = dialog(tie.getRound().getLabel() + ": " + tie, g);
        ButtonType save = new ButtonType("Save result", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, save);
        ((Button) d.getDialogPane().lookupButton(save)).addEventFilter(ActionEvent.ACTION, e -> {
            try {
                AppServices.get().knockout().recordLegResult(tie.getTieId(), leg.getLegNumber(),
                        Ui.requireInt(home, "Home goals", 0, 30), Ui.requireInt(away, "Away goals", 0, 30));
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                e.consume();
            }
        });
        Optional<ButtonType> r = d.showAndWait();
        if (r.isPresent() && r.get() == save) {
            if (tie.needsDecider()) {
                decide(tie);
            }
            return true;
        }
        return false;
    }

    /** UC-12 extension 3a: the aggregate is level, so extra time or penalties decide. */
    static boolean decide(KnockoutTie tie) {
        ComboBox<Club> winner = new ComboBox<>(FXCollections.observableArrayList(tie.getSeededClub(), tie.getUnseededClub()));
        ComboBox<String> method = new ComboBox<>(FXCollections.observableArrayList("Extra time", "Penalty shoot-out"));
        method.setValue("Penalty shoot-out");
        Label error = Ui.label("", "error-text");
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        g.add(Ui.hint("Aggregate " + tie.getAggregateLabel() + " - who went through?"), 0, 0, 2, 1);
        g.add(Ui.field("Winner", winner), 0, 1);
        g.add(Ui.field("Decided by", method), 1, 1);
        g.add(error, 0, 2, 2, 1);
        Dialog<ButtonType> d = dialog("Level on aggregate: " + tie, g);
        ButtonType save = new ButtonType("Confirm winner", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, save);
        ((Button) d.getDialogPane().lookupButton(save)).addEventFilter(ActionEvent.ACTION, e -> {
            try {
                if (winner.getValue() == null) {
                    Ui.markInvalid(winner);
                    throw new IllegalArgumentException("Choose the winner.");
                }
                AppServices.get().knockout().resolveTie(tie.getTieId(), winner.getValue().getClubId(),
                        "Extra time".equals(method.getValue()) ? KnockoutTie.DECIDED_BY_EXTRA_TIME : KnockoutTie.DECIDED_BY_PENALTIES);
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                e.consume();
            }
        });
        Optional<ButtonType> r = d.showAndWait();
        return r.isPresent() && r.get() == save;
    }

    private static Dialog<ButtonType> dialog(String header, GridPane content) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("ApexUCL");
        d.setHeaderText(header);
        d.initOwner(Ui.owner);
        d.getDialogPane().setContent(content);
        d.getDialogPane().getStylesheets().addAll(Ui.owner.getScene().getStylesheets());
        return d;
    }
}
