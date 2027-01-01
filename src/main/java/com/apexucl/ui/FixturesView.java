package com.apexucl.ui;

import com.apexucl.bl.controller.FixtureController;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.Venue;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** UC-04 Generate Swiss-Model Fixtures and UC-06 Reschedule League Phase Fixture. */
final class FixturesView extends ModuleView {

    private static final String ALL_CLUBS = "All clubs";

    private final Label status = Ui.banner("", "banner-info");
    private final Button generate = Ui.primary("Generate Swiss-Model Fixtures", this::generate);
    private final Button approve = Ui.success("Approve & Commit Schedule", this::approve);
    private final Button reschedule = Ui.secondary("Reschedule Match", this::reschedule);
    private final ComboBox<String> matchdayFilter = new ComboBox<>();
    private final ComboBox<String> clubFilter = new ComboBox<>();
    private final TableView<Fixture> list = new TableView<>();
    private final TableView<Club> matrix = new TableView<>();
    private final StackPane tableHost = new StackPane();
    private final Label countLabel = Ui.hint("");

    FixturesView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-04 / UC-06 · 144 matches: 2 opponents per pot, 4 home + 4 away, country protection, 48-hour rest";
    }

    private FixtureController ctl() {
        return app().fixtures();
    }

    @Override
    protected Node build() {
        List<String> mds = new ArrayList<>(List.of("All matchdays"));
        for (int i = 1; i <= 8; i++) {
            mds.add("Matchday " + i);
        }
        matchdayFilter.setItems(FXCollections.observableArrayList(mds));
        matchdayFilter.setValue("All matchdays");
        matchdayFilter.valueProperty().addListener((o, a, b) -> fillList());
        clubFilter.valueProperty().addListener((o, a, b) -> fillList());

        list.getColumns().add(Ui.col("ID", Fixture::getFixtureId, 75));
        list.getColumns().add(Ui.num("MD", Fixture::getMatchday, 45));
        list.getColumns().add(Ui.col("Date", f -> Ui.date(f.getKickOff()), 125));
        list.getColumns().add(Ui.col("Kick-off", f -> Ui.time(f.getKickOff()), 70));
        list.getColumns().add(Ui.clubCol("Home", Fixture::getHomeClub, 200));
        TableColumn<Fixture, String> score = Ui.col("Score", Fixture::getScoreline, 65);
        score.setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");
        list.getColumns().add(score);
        list.getColumns().add(Ui.clubCol("Away", Fixture::getAwayClub, 200));
        list.getColumns().add(Ui.col("Venue", f -> f.getVenue() == null ? "-" : f.getVenue().toString(), 230));
        TableColumn<Fixture, String> st = Ui.col("Status", f -> f.getStatus().name(), 110);
        st.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(null);
                setText(null);
                if (!empty && item != null) {
                    String variant = switch (FixtureStatus.valueOf(item)) {
                        case COMPLETED -> "chip-success";
                        case RESCHEDULED -> "chip-warning";
                        default -> "chip-muted";
                    };
                    setGraphic(Ui.chip(item, variant));
                }
            }
        });
        list.getColumns().add(st);
        list.setPrefHeight(560);
        list.setPlaceholder(new Label("No fixtures yet - lock the pots, then generate the schedule."));
        list.setRowFactory(t -> {
            TableRow<Fixture> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    reschedule();
                }
            });
            return row;
        });

        matrix.getColumns().add(Ui.clubCol("Club", c -> c, 200));
        matrix.getColumns().add(Ui.col("Pot", c -> String.valueOf(c.getPotNumber()), 45));
        for (int md = 1; md <= 8; md++) {
            int m = md;
            TableColumn<Club, String> c = new TableColumn<>("MD" + md);
            c.setCellValueFactory(cd -> new ReadOnlyStringWrapper(opponentLabel(cd.getValue(), m)));
            c.setPrefWidth(118);
            matrix.getColumns().add(c);
        }
        matrix.setPrefHeight(560);
        matrix.setPlaceholder(new Label("No fixtures yet."));

        ToggleGroup view = new ToggleGroup();
        ToggleButton asList = new ToggleButton("Fixture list");
        ToggleButton asMatrix = new ToggleButton("Club x matchday matrix");
        asList.setToggleGroup(view);
        asMatrix.setToggleGroup(view);
        asList.setSelected(true);
        asList.getStyleClass().add("btn-secondary");
        asMatrix.getStyleClass().add("btn-secondary");
        view.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null) {
                a.setSelected(true);
                return;
            }
            tableHost.getChildren().setAll(b == asMatrix ? matrix : list);
        });
        tableHost.getChildren().setAll(list);

        VBox top = Ui.card(null, null, Ui.row(10, generate, approve, Ui.grow(), reschedule), status);
        VBox table = Ui.card(null, null, Ui.row(10, asList, asMatrix, Ui.grow(), matchdayFilter, clubFilter, countLabel), tableHost,
                Ui.hint("Double-click a fixture (or select it and press Reschedule Match) to move it. "
                        + "Both clubs need 48 hours between matches."));
        return Ui.page(top, table);
    }

    @Override
    void refresh() {
        FixtureSchedule s = ctl().getSchedule();
        boolean approved = s != null && s.isApproved();
        generate.setDisable(!ctl().arePotsLocked() || approved);
        approve.setDisable(s == null || approved);
        reschedule.setDisable(!approved);
        if (!ctl().arePotsLocked()) {
            setStatus("Lock the seeding pots first (UC-03).", "banner-warning");
        } else if (s == null) {
            setStatus("Ready to generate the 36-team Swiss-model schedule.", "banner-info");
        } else if (!approved) {
            setStatus("Draft schedule: " + s.getTotalFixtures() + " fixtures" + (ctl().getLastAttempts() > 0
                    ? " found by the backtracking engine in " + ctl().getLastAttempts() + " attempt(s)" : "")
                    + ". Run the compliance audit, then approve.", "banner-info");
        } else {
            setStatus("Approved schedule: " + s.getTotalFixtures() + " fixtures, " + s.countCompleted()
                    + " results confirmed.", "banner-success");
        }
        List<String> clubs = new ArrayList<>();
        clubs.add(ALL_CLUBS);
        List<Club> sorted = new ArrayList<>(app().tournament().getClubs());
        sorted.sort(Comparator.comparing(Club::getName));
        for (Club c : sorted) {
            clubs.add(c.getName());
        }
        String keep = clubFilter.getValue();
        clubFilter.setItems(FXCollections.observableArrayList(clubs));
        clubFilter.setValue(keep == null || !clubs.contains(keep) ? ALL_CLUBS : keep);
        fillList();
        List<Club> matrixRows = new ArrayList<>(app().tournament().getClubs());
        matrixRows.sort(Comparator.comparingInt(Club::getPotNumber).thenComparing(Club::getName));
        matrix.setItems(FXCollections.observableArrayList(s == null ? List.of() : matrixRows));
        matrix.refresh();
    }

    private void fillList() {
        FixtureSchedule s = ctl().getSchedule();
        List<Fixture> rows = new ArrayList<>();
        if (s != null) {
            int md = matchdayFilter.getSelectionModel().getSelectedIndex();
            Club club = app().tournament().findClubByName(clubFilter.getValue());
            for (Fixture f : s.getFixtures()) {
                boolean mdOk = md <= 0 || f.getMatchday() == md;
                boolean clubOk = club == null || f.involves(club);
                if (mdOk && clubOk) {
                    rows.add(f);
                }
            }
        }
        list.setItems(FXCollections.observableArrayList(rows));
        countLabel.setText(rows.size() + " shown");
    }

    private static String opponentLabel(Club club, int matchday) {
        for (Fixture f : club.getFixtures()) {
            if (f.getMatchday() == matchday) {
                return (f.isHome(club) ? "H  " : "A  ") + f.getOpponentOf(club).getClubId()
                        + (f.hasFinalResult() ? "  " + (f.isHome(club) ? f.getScoreline()
                        : f.getResult().getAwayGoals() + " - " + f.getResult().getHomeGoals()) : "");
            }
        }
        return "";
    }

    private void setStatus(String text, String variant) {
        status.setText(text);
        status.getStyleClass().setAll("label", "banner", variant);
    }

    private void generate() {
        ctl().generateSwissFixtures();
        refresh();
    }

    private void approve() {
        if (Ui.confirm("Approve and commit the schedule?", "All 144 fixtures are saved with status SCHEDULED. "
                + "The schedule cannot be regenerated afterwards.", "Approve")) {
            ctl().approveSchedule();
            refresh();
            shell().refreshHeader();
        }
    }

    /** UC-06: the reschedule dialog. */
    private void reschedule() {
        Fixture selected = list.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new IllegalArgumentException("Select a fixture in the list first.");
        }
        ctl().selectFixture(selected.getFixtureId());
        Fixture f = ctl().requestReschedule();

        DatePicker date = new DatePicker(f.getKickOff() == null ? null : f.getKickOff().toLocalDate());
        TextField time = Ui.textField("HH:mm");
        time.setText(f.getKickOff() == null ? "21:00" : Ui.time(f.getKickOff()));
        ComboBox<Venue> venue = new ComboBox<>(FXCollections.observableArrayList(ctl().getVenues()));
        venue.setValue(f.getVenue());
        Label error = Ui.label("", "error-text");
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(10);
        g.add(Ui.label(f.toString(), "card-title"), 0, 0, 2, 1);
        g.add(Ui.hint("Currently " + Ui.dateTime(f.getKickOff()) + " at " + f.getVenue()), 0, 1, 2, 1);
        g.add(Ui.field("New date", date), 0, 2);
        g.add(Ui.field("Kick-off (CET)", time), 1, 2);
        g.add(Ui.field("Venue", venue), 0, 3, 2, 1);
        g.add(error, 0, 4, 2, 1);
        error.setMaxWidth(420);

        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Reschedule match");
        d.setHeaderText("Reschedule " + f.getFixtureId());
        d.initOwner(Ui.owner);
        d.getDialogPane().setContent(g);
        ButtonType save = new ButtonType("Save new schedule", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, save);
        d.getDialogPane().getStylesheets().addAll(Ui.owner.getScene().getStylesheets());
        Button saveButton = (Button) d.getDialogPane().lookupButton(save);
        saveButton.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            try {
                LocalTime t;
                try {
                    t = LocalTime.parse(time.getText().trim());
                } catch (DateTimeParseException ex) {
                    Ui.markInvalid(time);
                    throw new IllegalArgumentException("Kick-off must look like 21:00.");
                }
                if (date.getValue() == null) {
                    Ui.markInvalid(date);
                    throw new IllegalArgumentException("Choose the new date.");
                }
                ctl().submitNewSchedule(f.getFixtureId(), date.getValue(), t,
                        venue.getValue() == null ? null : venue.getValue().getVenueId());
            } catch (RuntimeException ex) { // extension 5a: stay in the dialog and show the clash
                error.setText(ex.getMessage());
                e.consume();
            }
        });
        Optional<ButtonType> r = d.showAndWait();
        if (r.isPresent() && r.get() == save) {
            Ui.info("Fixture rescheduled", f + " now kicks off " + Ui.dateTime(f.getKickOff()) + " at " + f.getVenue() + ".");
        }
        refresh();
    }
}
