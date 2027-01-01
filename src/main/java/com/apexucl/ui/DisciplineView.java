package com.apexucl.ui;

import com.apexucl.bl.controller.MatchdayController;
import com.apexucl.bl.domain.CardType;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.DisciplinaryRecord;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.PlayerStatus;
import com.apexucl.bl.domain.Suspension;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** UC-09 Manage Disciplinary Records & Suspensions. */
final class DisciplineView extends ModuleView {

    private final ComboBox<String> matchday = new ComboBox<>();
    private final ComboBox<Fixture> fixture = new ComboBox<>();
    private final ComboBox<Club> club = new ComboBox<>();
    private final ComboBox<Player> player = new ComboBox<>();
    private final TextField minute = Ui.textField("Minute");
    private final ToggleButton yellow = new ToggleButton("Yellow card");
    private final ToggleButton red = new ToggleButton("Red card");
    private final Label panelInfo = Ui.hint("Open the incident panel for a fixture.");
    private final VBox form = new VBox(12);
    private final TableView<DisciplinaryRecord> cards = new TableView<>();
    private final TableView<Suspension> bulletin = new TableView<>();

    DisciplineView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-09 · Cards across the 8-match league phase; 3 yellows or 1 red = ban for the next matchday";
    }

    private MatchdayController ctl() {
        return app().matchday();
    }

    @Override
    protected Node build() {
        List<String> mds = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            mds.add("Matchday " + i);
        }
        matchday.setItems(FXCollections.observableArrayList(mds));
        matchday.setValue("Matchday 1");
        matchday.valueProperty().addListener((o, a, b) -> fillFixtures());
        fixture.setPromptText("Fixture");
        fixture.setPrefWidth(380);
        club.setPromptText("Club");
        club.valueProperty().addListener((o, a, c) -> player.setItems(c == null
                ? FXCollections.observableArrayList() : FXCollections.observableArrayList(c.getSquad())));
        player.setPromptText("Rostered player");
        player.setPrefWidth(280);
        minute.setPrefWidth(80);
        ToggleGroup type = new ToggleGroup();
        yellow.setToggleGroup(type);
        red.setToggleGroup(type);
        yellow.setSelected(true);
        yellow.setStyle("-fx-background-color: #fde68a; -fx-font-weight: bold; -fx-background-radius: 8;");
        red.setStyle("-fx-background-color: #fecaca; -fx-font-weight: bold; -fx-background-radius: 8;");
        type.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null) {
                a.setSelected(true);
            }
        });

        VBox chooser = Ui.card("Disciplinary Incident Panel", null,
                Ui.row(10, matchday, fixture, Ui.primary("Open Panel", this::openPanel)), panelInfo);

        form.getChildren().setAll(Ui.fieldLabel("Record a card"),
                Ui.row(10, club, player, minute, yellow, red, Ui.success("Record Card", this::recordCard)));
        form.getStyleClass().add("card");
        form.setDisable(true);

        cards.getColumns().add(Ui.col("Min", r -> r.getMinute() + "'", 55));
        cards.getColumns().add(Ui.col("Card", r -> r.getCardType().name(), 80));
        cards.getColumns().add(Ui.col("Player", r -> r.getPlayer().getName(), 200));
        cards.getColumns().add(Ui.col("Club", r -> r.getPlayer().getClub().getName(), 170));
        cards.getColumns().add(Ui.col("Season yellows", r -> String.valueOf(r.getPlayer().countYellowCards()), 110));
        cards.setPrefHeight(220);
        cards.setPlaceholder(new Label("No cards in this fixture."));
        VBox cardsCard = Ui.card("Cards in this fixture", null, cards,
                Ui.row(8, Ui.danger("Delete Card", this::deleteCard), Ui.hint("Deleting a card also lifts the ban it caused.")));
        HBox.setHgrow(cardsCard, Priority.ALWAYS);

        bulletin.getColumns().add(Ui.col("Player", s -> s.getTriggeredBy().getPlayer().getName(), 190));
        bulletin.getColumns().add(Ui.col("Club", s -> s.getTriggeredBy().getPlayer().getClub().getName(), 160));
        bulletin.getColumns().add(Ui.col("Reason", Suspension::getReason, 150));
        bulletin.getColumns().add(Ui.col("Banned for", s -> s.getStartMatchday() > 8 ? "Knockout match 1"
                : "Matchday " + s.getStartMatchday(), 120));
        bulletin.setPrefHeight(220);
        bulletin.setPlaceholder(new Label("No active suspensions."));
        VBox bulletinCard = Ui.card("Official suspension bulletin", null, bulletin);
        HBox.setHgrow(bulletinCard, Priority.ALWAYS);

        return Ui.page(chooser, form, Ui.row(16, cardsCard, bulletinCard));
    }

    @Override
    void refresh() {
        fillFixtures();
        cards.setItems(FXCollections.observableArrayList(ctl().getCardsForFixture()));
        bulletin.setItems(FXCollections.observableArrayList(ctl().getSuspensionBulletin()));
    }

    private void fillFixtures() {
        FixtureSchedule s = app().tournament().getSchedule();
        int md = matchday.getSelectionModel().getSelectedIndex() + 1;
        fixture.setItems(s == null || !s.isApproved() ? FXCollections.observableArrayList()
                : FXCollections.observableArrayList(s.getFixturesByMatchday(md)));
    }

    private void openPanel() {
        Fixture f = fixture.getValue();
        if (f == null) {
            Ui.markInvalid(fixture);
            throw new IllegalArgumentException("Choose a fixture.");
        }
        Ui.clearInvalid(fixture);
        List<Player> players = ctl().openDisciplinaryPanel(f.getFixtureId());
        panelInfo.setText(f.getFixtureId() + "  ·  " + f + "  ·  " + Ui.dateTime(f.getKickOff()) + "  ·  "
                + players.size() + " rostered players  ·  status " + f.getStatus());
        club.setItems(FXCollections.observableArrayList(f.getHomeClub(), f.getAwayClub()));
        club.setValue(f.getHomeClub());
        form.setDisable(false);
        refresh();
    }

    private void recordCard() {
        Club c = club.getValue();
        Player p = player.getValue();
        if (c == null || p == null) {
            Ui.markInvalid(p == null ? player : club);
            throw new IllegalArgumentException("Choose the club and a rostered player."); // extension 2a
        }
        Ui.clearInvalid(player, club);
        int m = Ui.requireInt(minute, "Minute", 1, 120);
        PlayerStatus status = ctl().recordCard(p.getPlayerId(), c.getClubId(), m, red.isSelected() ? CardType.RED : CardType.YELLOW);
        minute.clear();
        if (status == PlayerStatus.SUSPENDED) {
            Ui.info("Suspension applied", p.getName() + " reached the suspension threshold and is flagged SUSPENDED "
                    + "for the next matchday.");
        }
        refresh();
    }

    private void deleteCard() {
        DisciplinaryRecord r = cards.getSelectionModel().getSelectedItem();
        if (r == null) {
            throw new IllegalArgumentException("Select a card first.");
        }
        if (Ui.confirm("Delete this card?", r.getCardType() + " for " + r.getPlayer().getName() + " (" + r.getMinute() + "')", "Delete")) {
            ctl().deleteCard(r);
            refresh();
        }
    }
}
