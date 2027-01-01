package com.apexucl.ui;

import com.apexucl.bl.AppServices;
import com.apexucl.bl.controller.AuthenticationException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** UC-01 Authenticate System User: the centralised authentication portal. */
final class LoginView {

    private final ApexUCLApp app;

    LoginView(ApexUCLApp app) {
        this.app = app;
    }

    Parent build() {
        // brand panel
        Label logo = Ui.label("ApexUCL", "login-logo");
        Label tag = Ui.label("Autonomous 36-team Swiss-model league & knockout orchestration for the "
                + "UEFA Champions League.", "login-tag");
        tag.setMaxWidth(420);
        VBox facts = new VBox(10,
                Ui.label("•  36 clubs, one league table", "login-fact"),
                Ui.label("•  144 constraint-checked fixtures", "login-fact"),
                Ui.label("•  Live standings with UEFA tie-breakers", "login-fact"),
                Ui.label("•  Play-offs to the Final in Budapest", "login-fact"));
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Node ucl = ClubBadge.competitionLogo(130);
        Node logoRow = ucl == null ? logo : new VBox(14, ucl, logo);
        VBox brand = new VBox(18, logoRow, tag, spacer, facts,
                Ui.label("Season 2025/26  ·  Software Design & Analysis project", "brand-sub"));
        brand.getStyleClass().add("login-brand");
        brand.setPrefWidth(520);

        // form panel
        TextField user = Ui.textField("e.g. admin");
        PasswordField pass = new PasswordField();
        pass.setPromptText("Password");
        pass.textProperty().addListener((o, a, b) -> Ui.clearInvalid(pass));
        Label error = Ui.label("", "error-text");
        error.setMaxWidth(360);
        Button signIn = Ui.primary("Sign in", () -> { });
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> login(user, pass, error));

        VBox form = new VBox(14,
                Ui.label("Sign in", "login-title"),
                Ui.hint("Tournament Admins and Match Officials use their own accounts. The account locks after "
                        + "3 failed attempts."),
                Ui.field("User ID", user),
                Ui.field("Password", pass),
                error,
                signIn,
                Ui.hint("Demo accounts:  admin / admin123  ·  official / official123"),
                Ui.hint("Database: " + AppServices.get().databaseTarget()));
        form.getStyleClass().add("login-form");
        form.setMaxWidth(460);
        form.setAlignment(Pos.CENTER_LEFT);
        VBox formWrap = new VBox(form);
        formWrap.setAlignment(Pos.CENTER);
        formWrap.setPadding(new Insets(20));
        formWrap.setStyle("-fx-background-color: white;");
        HBox.setHgrow(formWrap, Priority.ALWAYS);

        HBox root = new HBox(brand, formWrap);
        root.setFillHeight(true);
        user.requestFocus();
        return root;
    }

    private void login(TextField user, PasswordField pass, Label error) {
        error.setText("");
        try {
            AppServices.get().auth().login(user.getText(), pass.getText());
            app.showShell();
        } catch (AuthenticationException e) {
            error.setText(e.getMessage());
            Ui.markInvalid(pass);
            if (!e.isLocked()) {
                pass.clear();
            }
        } catch (IllegalArgumentException e) {
            error.setText(e.getMessage());
            Ui.markInvalid(user.getText().isBlank() ? user : pass);
        } catch (RuntimeException e) {
            Ui.error(e);
        }
    }
}
