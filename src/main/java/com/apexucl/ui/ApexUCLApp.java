package com.apexucl.ui;

import com.apexucl.bl.AppServices;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;

/** JavaFX application: connects to MySQL, then shows the login portal (UC-01 steps 1-2). */
public class ApexUCLApp extends Application {

    private final StackPane root = new StackPane();
    private Stage stage;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        Ui.owner = primaryStage;
        Ui.overlayHost = root;
        Scene scene = new Scene(root, 1360, 840);
        scene.getStylesheets().add(Objects.requireNonNull(
                ApexUCLApp.class.getResource("/css/apexucl.css")).toExternalForm());
        primaryStage.setTitle("ApexUCL - UEFA Champions League 2025/26 Tournament Management");
        primaryStage.setMinWidth(1180);
        primaryStage.setMinHeight(720);
        primaryStage.setScene(scene);
        primaryStage.show();
        connect();
    }

    /** Starts the database and loads the tournament on a background thread. */
    void connect() {
        VBox box = new VBox(14, new ProgressIndicator(), Ui.label("Connecting to the ApexUCL database...", "card-title"));
        box.setAlignment(Pos.CENTER);
        show(box);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                AppServices.get().start();
                return null;
            }
        };
        task.setOnSucceeded(e -> showLogin());
        task.setOnFailed(e -> showDatabaseError(task.getException()));
        Thread t = new Thread(task, "apexucl-start");
        t.setDaemon(true);
        t.start();
    }

    void showLogin() {
        AppServices.get().auth().launchApplication();
        show(new LoginView(this).build());
    }

    void showShell() {
        show(new MainShell(this).build());
    }

    private void showDatabaseError(Throwable e) {
        Label msg = Ui.label(e.getMessage() == null ? e.toString() : e.getMessage(), "error-text");
        msg.setWrapText(true);
        msg.setMaxWidth(620);
        VBox card = Ui.card("Cannot open the database",
                "ApexUCL stores everything in MySQL. With XAMPP: open the XAMPP Control Panel, press Start next to "
                        + "MySQL, then try again. The database and tables are created automatically.",
                msg, Ui.hint("Connection: " + safeTarget()),
                Ui.row(10, Ui.primary("Try again", this::connect)));
        card.setMaxWidth(680);
        card.setMaxHeight(VBox.USE_PREF_SIZE);
        show(card);
    }

    private static String safeTarget() {
        try {
            return AppServices.get().databaseTarget();
        } catch (RuntimeException ex) {
            return "see db.properties";
        }
    }

    private void show(Parent content) {
        root.getChildren().setAll(content);
    }

    Stage getStage() {
        return stage;
    }

    @Override
    public void stop() {
        AppServices.get().shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
