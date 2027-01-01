package com.apexucl.ui;

import com.apexucl.bl.controller.ClubController;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.DuplicateClubException;
import com.apexucl.bl.domain.NationalAssociation;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.service.CoefficientServiceException;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;

/** UC-02 Manage Club Registrations & Coefficients (plus each club's squad). */
final class ClubsView extends ModuleView {

    private final TextField name = Ui.textField("Club name, e.g. Kairat");
    private final ComboBox<NationalAssociation> association = new ComboBox<>();
    private final TextField coefficient = Ui.textField("Fetched from UEFA");
    private final TextField stadium = Ui.textField("Home stadium");
    private final TextField city = Ui.textField("City");
    private final TextField capacity = Ui.textField("Capacity");
    private final CheckBox titleHolder = new CheckBox("Reigning champion (title holder)");
    private final Label coeffStatus = Ui.hint("Enter the name and association, then fetch the official coefficient.");
    private final Label countLabel = Ui.label("", "chip");
    private final Label lockedBanner = Ui.banner("", "banner-info");
    private final Button fetch = Ui.primary("Fetch Coefficient", this::fetchCoefficient);
    private final Button confirm = Ui.success("Confirm Entry", this::confirmEntry);
    private final Button saveEdit = Ui.primary("Save Changes", this::saveEdit);
    private final Button cancelEdit = Ui.secondary("Cancel", this::clearForm);
    private final Label formTitle = Ui.label("Register a club", "card-title");

    private final TableView<Club> clubs = new TableView<>();
    private final TableView<Player> squad = new TableView<>();
    private final Label squadTitle = Ui.label("Squad", "card-title");
    private final TextField playerName = Ui.textField("Player name");
    private final TextField shirt = Ui.textField("#");
    private final ComboBox<String> position = new ComboBox<>(FXCollections.observableArrayList("GK", "DF", "MF", "FW"));

    private String editingClubId;
    private boolean manualCoefficient;

    ClubsView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-02 · Register the 36 qualified clubs with their national association and 5-year UEFA coefficient";
    }

    private ClubController ctl() {
        return app().clubs();
    }

    @Override
    protected Node build() {
        association.setPromptText("Association");
        association.valueProperty().addListener((o, a, b) -> Ui.clearInvalid(association));
        coefficient.setEditable(false);
        shirt.setPrefWidth(60);
        position.setValue("MF");

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.add(Ui.field("Club name", name), 0, 0, 2, 1);
        grid.add(Ui.field("National association", association), 0, 1, 2, 1);
        grid.add(Ui.row(8, Ui.field("5-year coefficient", coefficient), fetch), 0, 2, 2, 1);
        grid.add(coeffStatus, 0, 3, 2, 1);
        grid.add(Ui.field("Home stadium", stadium), 0, 4, 2, 1);
        grid.add(Ui.field("City", city), 0, 5);
        grid.add(Ui.field("Capacity", capacity), 1, 5);
        grid.add(titleHolder, 0, 6, 2, 1);
        HBox.setHgrow(coefficient, Priority.ALWAYS);

        HBox actions = Ui.row(8, confirm, saveEdit, cancelEdit, Ui.grow());
        VBox form = new VBox(12, Ui.row(8, formTitle, Ui.grow(), countLabel), lockedBanner, grid, actions);
        form.getStyleClass().add("card");
        form.setPrefWidth(400);
        form.setMinWidth(380);

        clubs.getColumns().add(Ui.col("ID", Club::getClubId, 60));
        clubs.getColumns().add(Ui.clubCol("Club", c -> c, 220));
        clubs.getColumns().add(Ui.col("Assoc.", c -> c.getAssociation().getCode(), 60));
        clubs.getColumns().add(Ui.col("Coefficient", c -> Ui.coefficient(c.getCoefficient()), 90));
        clubs.getColumns().add(Ui.col("Stadium", c -> c.getHomeVenue() == null ? "-" : c.getHomeVenue().getStadiumName(), 190));
        clubs.getColumns().add(Ui.col("Pot", c -> c.getPotNumber() == 0 ? "-" : String.valueOf(c.getPotNumber()), 45));
        clubs.getColumns().add(Ui.num("Players", c -> c.getSquad().size(), 65));
        clubs.getColumns().add(Ui.col("Title", c -> c.isTitleHolder() ? "Holder" : "", 60));
        clubs.setPrefHeight(420);
        clubs.setPlaceholder(new Label("No clubs registered yet - use the form or Demo Tools."));
        clubs.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showSquad(b));

        Button edit = Ui.secondary("Edit", this::startEdit);
        Button delete = Ui.danger("Delete", this::deleteClub);
        VBox listCard = Ui.card("Registered clubs", null, clubs, Ui.row(8, edit, delete, Ui.grow(),
                Ui.hint("Registration closes when the seeding pots are locked.")));
        HBox.setHgrow(listCard, Priority.ALWAYS);

        squad.getColumns().add(Ui.num("#", Player::getShirtNumber, 45));
        squad.getColumns().add(Ui.col("Player", Player::getName, 200));
        squad.getColumns().add(Ui.col("Pos", Player::getPosition, 50));
        squad.getColumns().add(Ui.col("Yellows", p -> String.valueOf(p.countYellowCards()), 65));
        squad.getColumns().add(Ui.col("Status", p -> p.getStatus().name(), 95));
        squad.setPrefHeight(230);
        squad.setPlaceholder(new Label("Select a club to see its squad."));
        squad.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> {
            if (p != null) {
                playerName.setText(p.getName());
                shirt.setText(String.valueOf(p.getShirtNumber()));
                position.setValue(p.getPosition());
            }
        });
        HBox.setHgrow(playerName, Priority.ALWAYS);
        VBox squadCard = new VBox(10, squadTitle, squad,
                Ui.row(8, playerName, shirt, position),
                Ui.row(8, Ui.primary("Add Player", this::addPlayer), Ui.secondary("Update Player", this::updatePlayer),
                        Ui.danger("Remove Player", this::removePlayer)));
        squadCard.getStyleClass().add("card");

        return Ui.page(Ui.row(16, form, listCard), squadCard);
    }

    @Override
    void refresh() {
        List<NationalAssociation> list = ctl().getAssociations();
        NationalAssociation selected = association.getValue();
        association.setItems(FXCollections.observableArrayList(list));
        association.setValue(selected);
        Club keep = clubs.getSelectionModel().getSelectedItem();
        clubs.setItems(FXCollections.observableArrayList(ctl().getClubs()));
        if (keep != null && ctl().getClubs().contains(keep)) {
            clubs.getSelectionModel().select(keep);
        }
        countLabel.setText(ctl().getRegisteredCount() + " / 36 registered");
        boolean locked = ctl().arePotsLocked();
        lockedBanner.setText("The seeding pots are locked, so the 36 clubs are final. Squads can still be edited.");
        lockedBanner.setVisible(locked);
        lockedBanner.setManaged(locked);
        for (Node n : List.of(name, association, stadium, city, capacity, titleHolder, fetch)) {
            n.setDisable(locked);
        }
        boolean editing = editingClubId != null;
        confirm.setVisible(!editing);
        confirm.setManaged(!editing);
        confirm.setDisable(locked);
        saveEdit.setVisible(editing);
        saveEdit.setManaged(editing);
        formTitle.setText(editing ? "Edit " + editingClubId : "Register a club");
        showSquad(clubs.getSelectionModel().getSelectedItem());
    }

    // ---- UC-02 main success scenario -----------------------------------------------------------------

    private void fetchCoefficient() {
        String n = Ui.requireText(name, "club name");
        NationalAssociation na = requireAssociation();
        try {
            double c = ctl().fetchCoefficient(n, na.getCode());
            coefficient.setText(Ui.coefficient(c));
            coefficient.setEditable(false);
            manualCoefficient = false;
            coeffStatus.setText("Official UEFA coefficient received. Review it and confirm the entry.");
        } catch (CoefficientServiceException e) { // extension 4a
            coefficient.setText("");
            coefficient.setEditable(true);
            coefficient.setPromptText("Enter manually");
            manualCoefficient = true;
            Ui.markInvalid(coefficient);
            coeffStatus.setText(e.getMessage());
            coefficient.requestFocus();
        }
    }

    private void confirmEntry() {
        preparePending();
        try {
            int count = ctl().confirmClubEntry();
            Ui.info("Club registered", name.getText().trim() + " is registered (" + count + " of 36).");
            clearForm();
        } catch (DuplicateClubException e) { // extension 7a
            Alert a = Ui.alert(Alert.AlertType.CONFIRMATION, "Duplicate club entry",
                    e.getExisting().getName() + " is already registered. Update the existing record with these details?");
            ButtonType update = new ButtonType("Update existing", ButtonBar.ButtonData.OK_DONE);
            a.getButtonTypes().setAll(ButtonType.CANCEL, update);
            Optional<ButtonType> r = a.showAndWait();
            if (r.isPresent() && r.get() == update) {
                ctl().updateExistingClub();
                clearForm();
            }
        }
        refresh();
    }

    private void preparePending() {
        String n = Ui.requireText(name, "club name");
        NationalAssociation na = requireAssociation();
        if (manualCoefficient || coefficient.getText().isBlank()) {
            if (coefficient.getText().isBlank() && !manualCoefficient) {
                Ui.markInvalid(coefficient);
                throw new IllegalArgumentException("Fetch the coefficient first.");
            }
            ctl().enterCoefficientManually(n, na.getCode(), Ui.requireDouble(coefficient, "Coefficient", 0, 300));
        } else {
            ctl().fetchCoefficient(n, na.getCode()); // re-confirms the fetched value for this name
        }
        ctl().setPendingDetails(Ui.requireText(stadium, "home stadium"), Ui.requireText(city, "city"),
                Ui.requireInt(capacity, "Capacity", 1000, 150_000), titleHolder.isSelected());
    }

    private NationalAssociation requireAssociation() {
        if (association.getValue() == null) {
            Ui.markInvalid(association);
            throw new IllegalArgumentException("Choose the national association.");
        }
        return association.getValue();
    }

    // ---- maintenance ----------------------------------------------------------------------------------

    private void startEdit() {
        Club c = requireSelectedClub();
        editingClubId = c.getClubId();
        name.setText(c.getName());
        association.setValue(ctl().getAssociations().stream()
                .filter(a -> a.getCode().equals(c.getAssociation().getCode())).findFirst().orElse(null));
        coefficient.setText(Ui.coefficient(c.getCoefficient()));
        coefficient.setEditable(true);
        if (c.getHomeVenue() != null) {
            stadium.setText(c.getHomeVenue().getStadiumName());
            city.setText(c.getHomeVenue().getCity());
            capacity.setText(String.valueOf(c.getHomeVenue().getCapacity()));
        }
        titleHolder.setSelected(c.isTitleHolder());
        coeffStatus.setText("Editing an existing club - the coefficient can be corrected by hand.");
        refresh();
    }

    private void saveEdit() {
        ctl().updateClub(editingClubId, Ui.requireText(name, "club name"), requireAssociation().getCode(),
                Ui.requireDouble(coefficient, "Coefficient", 0, 300), Ui.requireText(stadium, "home stadium"),
                Ui.requireText(city, "city"), Ui.requireInt(capacity, "Capacity", 1000, 150_000), titleHolder.isSelected());
        clearForm();
        refresh();
    }

    private void deleteClub() {
        Club c = requireSelectedClub();
        if (Ui.confirm("Delete " + c.getName() + "?", "The club and its squad are removed from the database.", "Delete")) {
            ctl().deleteClub(c.getClubId());
            refresh();
        }
    }

    private void clearForm() {
        editingClubId = null;
        manualCoefficient = false;
        for (TextField f : List.of(name, coefficient, stadium, city, capacity)) {
            f.clear();
            Ui.clearInvalid(f);
        }
        coefficient.setEditable(false);
        coefficient.setPromptText("Fetched from UEFA");
        association.setValue(null);
        titleHolder.setSelected(false);
        coeffStatus.setText("Enter the name and association, then fetch the official coefficient.");
        try {
            ctl().openClubRegistration();
        } catch (IllegalStateException ignored) {
            // registration closed: the form stays disabled
        }
        refresh();
    }

    // ---- squad ------------------------------------------------------------------------------------------

    private void showSquad(Club c) {
        squadTitle.setText(c == null ? "Squad" : "Squad - " + c.getName());
        squad.setItems(c == null ? FXCollections.observableArrayList() : FXCollections.observableArrayList(c.getSquad()));
    }

    private void addPlayer() {
        Club c = requireSelectedClub();
        ctl().addPlayer(c.getClubId(), Ui.requireText(playerName, "player name"),
                Ui.requireInt(shirt, "Shirt number", 1, 99), position.getValue());
        playerName.clear();
        shirt.clear();
        refresh();
    }

    private void updatePlayer() {
        Player p = requireSelectedPlayer();
        ctl().updatePlayer(p.getPlayerId(), Ui.requireText(playerName, "player name"),
                Ui.requireInt(shirt, "Shirt number", 1, 99), position.getValue());
        refresh();
    }

    private void removePlayer() {
        Player p = requireSelectedPlayer();
        if (Ui.confirm("Remove " + p.getName() + "?", "Their cards are removed too.", "Remove")) {
            ctl().removePlayer(p.getPlayerId());
            refresh();
        }
    }

    private Club requireSelectedClub() {
        Club c = clubs.getSelectionModel().getSelectedItem();
        if (c == null) {
            throw new IllegalArgumentException("Select a club in the table first.");
        }
        return c;
    }

    private Player requireSelectedPlayer() {
        Player p = squad.getSelectionModel().getSelectedItem();
        if (p == null) {
            throw new IllegalArgumentException("Select a player in the squad first.");
        }
        return p;
    }
}
