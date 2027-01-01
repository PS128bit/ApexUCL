package com.apexucl.ui;

import com.apexucl.bl.domain.Club;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Small factory of styled JavaFX widgets and dialogs shared by every screen. */
final class Ui {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK);
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.UK);

    static Window owner;
    static StackPane overlayHost;

    private Ui() {
    }

    // ---- text ----------------------------------------------------------------------------------------

    static Label label(String text, String styleClass) {
        Label l = new Label(text);
        l.getStyleClass().add(styleClass);
        return l;
    }

    static Label fieldLabel(String text) {
        return label(text.toUpperCase(Locale.ROOT), "field-label");
    }

    static Label hint(String text) {
        Label l = label(text, "hint");
        l.setWrapText(true);
        return l;
    }

    static Label chip(String text, String variant) {
        Label l = label(text, "chip");
        if (variant != null) {
            l.getStyleClass().add(variant);
        }
        return l;
    }

    static Label banner(String text, String variant) {
        Label l = label(text, "banner");
        l.getStyleClass().add(variant);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    // ---- buttons -------------------------------------------------------------------------------------

    static Button button(String text, String styleClass, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add(styleClass);
        b.setOnAction(e -> attempt(action));
        return b;
    }

    static Button primary(String text, Runnable action) {
        return button(text, "btn-primary", action);
    }

    static Button secondary(String text, Runnable action) {
        return button(text, "btn-secondary", action);
    }

    static Button danger(String text, Runnable action) {
        return button(text, "btn-danger", action);
    }

    static Button success(String text, Runnable action) {
        return button(text, "btn-success", action);
    }

    // ---- layout -------------------------------------------------------------------------------------

    static VBox card(String title, String subtitle, Node... content) {
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        if (title != null) {
            box.getChildren().add(label(title, "card-title"));
        }
        if (subtitle != null) {
            Label sub = label(subtitle, "card-sub");
            sub.setWrapText(true);
            box.getChildren().add(sub);
        }
        box.getChildren().addAll(content);
        return box;
    }

    static HBox row(double spacing, Node... nodes) {
        HBox box = new HBox(spacing, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static Region grow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    static VBox field(String label, Region input) {
        input.setMaxWidth(Double.MAX_VALUE);
        return new VBox(4, fieldLabel(label), input);
    }

    static VBox page(Node... nodes) {
        VBox box = new VBox(16, nodes);
        box.setPadding(new Insets(0));
        return box;
    }

    // ---- tables -------------------------------------------------------------------------------------

    static <S> TableColumn<S, String> col(String title, Function<S, String> value, double width) {
        TableColumn<S, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyStringWrapper(value.apply(cd.getValue())));
        c.setPrefWidth(width);
        c.setReorderable(false);
        return c;
    }

    static <S> TableColumn<S, Number> num(String title, Function<S, Number> value, double width) {
        TableColumn<S, Number> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(value.apply(cd.getValue())));
        c.setPrefWidth(width);
        c.setReorderable(false);
        c.setStyle("-fx-alignment: CENTER;");
        return c;
    }

    /** Table column showing a club badge and a text (club name by default). */
    static <S> TableColumn<S, S> clubCol(String title, Function<S, Club> club, Function<S, String> text, double width) {
        TableColumn<S, S> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue()));
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(S item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(empty || item == null ? null
                        : ClubBadge.withName(club.apply(item), 22, text.apply(item), "badge-name"));
            }
        });
        c.setPrefWidth(width);
        c.setSortable(false);
        c.setReorderable(false);
        return c;
    }

    static <S> TableColumn<S, S> clubCol(String title, Function<S, Club> club, double width) {
        return clubCol(title, club, s -> club.apply(s) == null ? "TBD" : club.apply(s).getName(), width);
    }

    // ---- input validation (invalid fields turn red) ---------------------------------------------------

    static String requireText(TextInputControl field, String name) {
        String v = field.getText() == null ? "" : field.getText().trim();
        if (v.isEmpty()) {
            markInvalid(field);
            throw new IllegalArgumentException("Enter the " + name + ".");
        }
        clearInvalid(field);
        return v;
    }

    static int requireInt(TextInputControl field, String name, int min, int max) {
        String v = field.getText() == null ? "" : field.getText().trim().replace(",", "");
        try {
            int n = Integer.parseInt(v);
            if (n < min || n > max) {
                throw new NumberFormatException();
            }
            clearInvalid(field);
            return n;
        } catch (NumberFormatException e) {
            markInvalid(field);
            throw new IllegalArgumentException(name + " must be a whole number from " + min + " to " + max + ".");
        }
    }

    static double requireDouble(TextInputControl field, String name, double min, double max) {
        String v = field.getText() == null ? "" : field.getText().trim().replace(",", ".");
        try {
            double d = Double.parseDouble(v);
            if (Double.isNaN(d) || d < min || d > max) {
                throw new NumberFormatException();
            }
            clearInvalid(field);
            return d;
        } catch (NumberFormatException e) {
            markInvalid(field);
            throw new IllegalArgumentException(name + " must be a number from " + min + " to " + max + ".");
        }
    }

    static void markInvalid(Node node) {
        if (!node.getStyleClass().contains("invalid")) {
            node.getStyleClass().add("invalid");
        }
    }

    static void clearInvalid(Node... nodes) {
        for (Node n : nodes) {
            n.getStyleClass().remove("invalid");
        }
    }

    static TextField textField(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        f.textProperty().addListener((o, a, b) -> clearInvalid(f));
        return f;
    }

    // ---- dialogs ------------------------------------------------------------------------------------

    /** Runs an action and shows any business-rule or database error in a dialog. */
    static void attempt(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            error(e);
        }
    }

    static void error(Throwable e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        Alert a = alert(Alert.AlertType.ERROR, "That did not work", message);
        a.showAndWait();
    }

    static void info(String header, String message) {
        alert(Alert.AlertType.INFORMATION, header, message).showAndWait();
    }

    static boolean confirm(String header, String message, String okText) {
        Alert a = alert(Alert.AlertType.CONFIRMATION, header, message);
        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        a.getButtonTypes().setAll(ButtonType.CANCEL, ok);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ok;
    }

    static Alert alert(Alert.AlertType type, String header, String message) {
        Alert a = new Alert(type);
        a.setTitle("ApexUCL");
        a.setHeaderText(header);
        a.setContentText(message);
        if (owner != null) {
            a.initOwner(owner);
        }
        a.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        a.getDialogPane().setMinWidth(440);
        return a;
    }

    /** Runs slow database work off the UI thread behind a busy overlay. */
    static <T> void runTask(String message, Supplier<T> work, Consumer<T> onSuccess) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        StackPane overlay = new StackPane();
        overlay.getStyleClass().add("busy-overlay");
        VBox box = new VBox(12, new ProgressIndicator(), label(message, "card-title"));
        box.getStyleClass().add("busy-card");
        box.setAlignment(Pos.CENTER);
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        overlay.getChildren().add(box);
        if (overlayHost != null) {
            overlayHost.getChildren().add(overlay);
        }
        task.setOnSucceeded(e -> {
            remove(overlay);
            onSuccess.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            remove(overlay);
            error(task.getException());
        });
        Thread t = new Thread(task, "apexucl-task");
        t.setDaemon(true);
        t.start();
    }

    private static void remove(Node overlay) {
        if (overlayHost != null) {
            overlayHost.getChildren().remove(overlay);
        }
    }

    // ---- formatting -----------------------------------------------------------------------------------

    static String date(LocalDateTime t) {
        return t == null ? "-" : DATE.format(t);
    }

    static String time(LocalDateTime t) {
        return t == null ? "-" : TIME.format(t);
    }

    static String dateTime(LocalDateTime t) {
        return t == null ? "TBC" : DATE_TIME.format(t);
    }

    static String coefficient(double c) {
        return String.format(Locale.UK, "%.3f", c);
    }
}
