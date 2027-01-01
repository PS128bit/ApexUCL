package com.apexucl.ui;

import com.apexucl.bl.controller.MatchdayController;
import com.apexucl.bl.domain.EventType;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.MatchEvent;
import com.apexucl.bl.domain.MatchResult;
import com.apexucl.bl.domain.Player;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** UC-07 Record Match Events & Final Scoreline: the live matchday console. */
final class MatchdayView extends ModuleView {

    private final ComboBox<String> matchday = new ComboBox<>();
    private final ListView<Fixture> open = new ListView<>();
    private final Label fixtureTitle = Ui.label("Select a fixture", "card-title");
    private final Label fixtureInfo = Ui.hint("Choose a scheduled fixture on the left to open the event logger.");
    private final TextField homeGoals = Ui.textField("0");
    private final TextField awayGoals = Ui.textField("0");
    private final Label homeName = Ui.label("Home", "field-label");
    private final Label awayName = Ui.label("Away", "field-label");
    private final TextField minute = Ui.textField("Min");
    private final ComboBox<EventType> eventType = new ComboBox<>(FXCollections.observableArrayList(EventType.values()));
    private final ComboBox<Player> player = new ComboBox<>();
    private final ListView<MatchEvent> events = new ListView<>();
    private final ComboBox<String> completion = new ComboBox<>(FXCollections.observableArrayList("In progress", "Final"));
    private final VBox logger = new VBox(12);
    private final TableView<Fixture> recent = new TableView<>();

    MatchdayView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-07 · Enter the final score and key events; confirmed results update the table automatically (Observer)";
    }

    private MatchdayController ctl() {
        return app().matchday();
    }

    @Override
    protected Node build() {
        List<String> mds = new ArrayList<>(List.of("All open fixtures"));
        for (int i = 1; i <= 8; i++) {
            mds.add("Matchday " + i);
        }
        matchday.setItems(FXCollections.observableArrayList(mds));
        matchday.setValue("All open fixtures");
        matchday.valueProperty().addListener((o, a, b) -> fillOpen());
        matchday.setMaxWidth(Double.MAX_VALUE);
        open.setPrefWidth(330);
        open.setPrefHeight(560);
        open.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Fixture f, boolean empty) {
                super.updateItem(f, empty);
                setText(empty || f == null ? null : "MD" + f.getMatchday() + "  ·  " + f.getHomeClub().getName()
                        + " vs " + f.getAwayClub().getName() + "\n" + Ui.dateTime(f.getKickOff())
                        + (f.getStatus() == FixtureStatus.RESCHEDULED ? "  (rescheduled)" : ""));
                setGraphic(empty || f == null ? null : new javafx.scene.layout.HBox(3,
                        ClubBadge.of(f.getHomeClub(), 22), ClubBadge.of(f.getAwayClub(), 22)));
                setGraphicTextGap(10);
            }
        });
        open.getSelectionModel().selectedItemProperty().addListener((o, a, f) -> {
            if (f != null) {
                Ui.attempt(() -> openFixture(f));
            }
        });
        open.setPlaceholder(new Label("No open fixtures."));
        VBox left = Ui.card("Live Matchday Console", null, matchday, open);
        left.setMinWidth(340);

        homeGoals.setPrefWidth(70);
        awayGoals.setPrefWidth(70);
        homeGoals.setStyle("-fx-font-size: 22px; -fx-alignment: center;");
        awayGoals.setStyle("-fx-font-size: 22px; -fx-alignment: center;");
        minute.setPrefWidth(70);
        eventType.setValue(EventType.GOAL);
        player.setPromptText("Player (either squad)");
        player.setPrefWidth(300);
        events.setPrefHeight(170);
        events.setPlaceholder(new Label("No events logged."));
        completion.setValue("In progress");

        GridPane score = new GridPane();
        score.setHgap(16);
        score.setVgap(6);
        score.add(homeName, 0, 0);
        score.add(awayName, 2, 0);
        score.add(homeGoals, 0, 1);
        score.add(Ui.label("-", "kpi-value"), 1, 1);
        score.add(awayGoals, 2, 1);
        Button setScore = Ui.secondary("Set Score", this::setScore);
        score.add(setScore, 3, 1);

        Button addEvent = Ui.primary("Log Event", this::logEvent);
        Button removeEvent = Ui.danger("Remove Event", this::removeEvent);
        Button submit = Ui.success("Submit Result", this::submit);
        Button cancel = Ui.secondary("Cancel", this::cancel);
        logger.getChildren().setAll(fixtureTitle, fixtureInfo,
                Ui.fieldLabel("Final score"), score,
                Ui.fieldLabel("Key match events"),
                Ui.row(8, minute, eventType, player, addEvent),
                events, Ui.row(8, removeEvent),
                Ui.row(10, Ui.field("Completion state", completion), Ui.grow(), cancel, submit));
        logger.getStyleClass().add("card");
        logger.setDisable(true);
        HBox.setHgrow(logger, Priority.ALWAYS);

        recent.getColumns().add(Ui.col("MD", f -> String.valueOf(f.getMatchday()), 45));
        recent.getColumns().add(Ui.col("Date", f -> Ui.date(f.getKickOff()), 125));
        recent.getColumns().add(Ui.clubCol("Home", Fixture::getHomeClub, 200));
        recent.getColumns().add(Ui.col("Score", Fixture::getScoreline, 70));
        recent.getColumns().add(Ui.clubCol("Away", Fixture::getAwayClub, 200));
        recent.getColumns().add(Ui.col("Events", f -> String.valueOf(f.getResult() == null ? 0 : f.getResult().getEvents().size()), 65));
        recent.getColumns().add(Ui.col("Recorded", f -> f.getResult() == null ? "" : Ui.dateTime(f.getResult().getRecordedAt()), 170));
        recent.setPrefHeight(260);
        recent.setPlaceholder(new Label("No confirmed results yet."));

        return Ui.page(Ui.row(16, left, logger), Ui.card("Latest confirmed results", null, recent));
    }

    @Override
    void refresh() {
        fillOpen();
        List<Fixture> done = new ArrayList<>();
        FixtureSchedule s = app().tournament().getSchedule();
        if (s != null) {
            for (Fixture f : s.getFixtures()) {
                if (f.hasFinalResult()) {
                    done.add(f);
                }
            }
        }
        done.sort((a, b) -> b.getResult().getRecordedAt() == null || a.getResult().getRecordedAt() == null ? 0
                : b.getResult().getRecordedAt().compareTo(a.getResult().getRecordedAt()));
        recent.setItems(FXCollections.observableArrayList(done.subList(0, Math.min(40, done.size()))));
    }

    private void fillOpen() {
        int md = matchday.getSelectionModel().getSelectedIndex();
        List<Fixture> rows = new ArrayList<>();
        for (Fixture f : ctl().getOpenFixtures()) {
            if (md <= 0 || f.getMatchday() == md) {
                rows.add(f);
            }
        }
        open.setItems(FXCollections.observableArrayList(rows));
        if (rows.isEmpty() && s() != null && !s().isApproved()) {
            open.setPlaceholder(new Label("Approve the schedule first (UC-04)."));
        }
    }

    private FixtureSchedule s() {
        return app().tournament().getSchedule();
    }

    private void openFixture(Fixture f) {
        ctl().selectFixture(f.getFixtureId());
        logger.setDisable(false);
        fixtureTitle.setText(f.getHomeClub().getName() + "  vs  " + f.getAwayClub().getName());
        fixtureTitle.setGraphic(new javafx.scene.layout.HBox(4, ClubBadge.of(f.getHomeClub(), 34), ClubBadge.of(f.getAwayClub(), 34)));
        fixtureTitle.setGraphicTextGap(12);
        fixtureInfo.setText(f.getFixtureId() + "  ·  Matchday " + f.getMatchday() + "  ·  " + Ui.dateTime(f.getKickOff())
                + "  ·  " + f.getVenue());
        homeName.setText(f.getHomeClub().getName().toUpperCase());
        awayName.setText(f.getAwayClub().getName().toUpperCase());
        homeGoals.setText("0");
        awayGoals.setText("0");
        completion.setValue("In progress");
        List<Player> squads = new ArrayList<>(f.getHomeClub().getSquad());
        squads.addAll(f.getAwayClub().getSquad());
        player.setItems(FXCollections.observableArrayList(squads));
        player.setValue(null);
        events.setItems(FXCollections.observableArrayList());
        ctl().enterScore(0, 0);
    }

    private void setScore() {
        int h = Ui.requireInt(homeGoals, "Home goals", 0, MatchResult.MAX_GOALS);
        int a = Ui.requireInt(awayGoals, "Away goals", 0, MatchResult.MAX_GOALS);
        ctl().enterScore(h, a);
    }

    private void logEvent() {
        setScore();
        int m = Ui.requireInt(minute, "Minute", 1, 120);
        if (player.getValue() == null) {
            Ui.markInvalid(player);
            throw new IllegalArgumentException("Choose the player.");
        }
        Ui.clearInvalid(player);
        ctl().logMatchEvent(m, eventType.getValue(), player.getValue().getPlayerId());
        events.setItems(FXCollections.observableArrayList(ctl().getCurrentFixture().getResult().getEvents()));
        minute.clear();
    }

    private void removeEvent() {
        MatchEvent e = events.getSelectionModel().getSelectedItem();
        if (e == null) {
            throw new IllegalArgumentException("Select an event to remove.");
        }
        ctl().removeEvent(e);
        events.setItems(FXCollections.observableArrayList(ctl().getCurrentFixture().getResult().getEvents()));
    }

    private void submit() {
        setScore();
        String state = "Final".equals(completion.getValue()) ? MatchdayController.COMPLETION_STATE_FINAL : "IN_PROGRESS";
        if (!MatchdayController.COMPLETION_STATE_FINAL.equals(state)) {
            Ui.markInvalid(completion);
        }
        MatchResult r = ctl().submitResult(state);
        Ui.clearInvalid(completion);
        Fixture f = r.getFixture();
        StringBuilder summary = new StringBuilder(f.getHomeClub().getName() + "  " + r.getHomeGoals() + " - "
                + r.getAwayGoals() + "  " + f.getAwayClub().getName() + "\n\n");
        if (r.getEvents().isEmpty()) {
            summary.append("No key events logged.");
        }
        for (MatchEvent e : r.getEvents()) {
            summary.append(e).append('\n');
        }
        summary.append("\nConfirming stores the result, sets the fixture to COMPLETED and recalculates the table.");
        if (Ui.confirm("Verify the result", summary.toString(), "Confirm submission")) {
            ctl().confirmSubmission();
            logger.setDisable(true);
            fixtureTitle.setText("Result saved");
            fixtureTitle.setGraphic(null);
            fixtureInfo.setText(f + " finished " + f.getScoreline() + ". The league table has been updated.");
            refresh();
        }
    }

    private void cancel() {
        ctl().cancelEntry();
        logger.setDisable(true);
        open.getSelectionModel().clearSelection();
        fixtureTitle.setText("Select a fixture");
        fixtureTitle.setGraphic(null);
        fixtureInfo.setText("Choose a scheduled fixture on the left to open the event logger.");
    }
}
