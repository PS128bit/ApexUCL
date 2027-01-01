package com.apexucl.ui;

import com.apexucl.bl.domain.Club;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A club's badge. If an image named after the club ID (e.g. ARS.png) is in the
 * "badges" folder (next to the app, or in src/main/resources/badges) that image
 * is shown; otherwise an original shield is drawn in the club's colours.
 */
final class ClubBadge {

    private static final String[] EXTENSIONS = {".png", ".jpg", ".jpeg", ".gif"};
    private static final Map<String, Color[]> COLOURS = loadColours();
    private static final Map<String, Optional<String>> IMAGE_URLS = new HashMap<>();

    private ClubBadge() {
    }

    /** The badge alone, size x size pixels. */
    static Node of(Club club, double size) {
        if (club == null) {
            return placeholder(size);
        }
        Optional<String> url = IMAGE_URLS.computeIfAbsent(club.getClubId().toUpperCase(Locale.ROOT), ClubBadge::findImage);
        return url.isPresent() ? image(url.get(), size) : shield(club, size);
    }

    /** Full competition logo from badges/UCL.(png|jpg|gif), or null when no file has been added. */
    static Node competitionLogo(double height) {
        return logoImage("UCL", height);
    }

    /** Small competition mark (badges/UCL_BALL.png) for tight spaces; falls back to the full logo. */
    static Node competitionMark(double height) {
        Node mark = logoImage("UCL_BALL", height);
        return mark != null ? mark : competitionLogo(height);
    }

    private static Node logoImage(String id, double height) {
        Optional<String> url = IMAGE_URLS.computeIfAbsent(id, ClubBadge::findImage);
        if (url.isEmpty()) {
            return null;
        }
        ImageView view = new ImageView(new Image(url.get(), 0, height * 2, true, true, true));
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    /** Badge followed by the club name. */
    static HBox withName(Club club, double size, String text, String styleClass) {
        Label name = Ui.label(text, styleClass);
        name.setMinWidth(0);
        HBox box = new HBox(8, of(club, size), name);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static HBox withName(Club club, double size) {
        return withName(club, size, club == null ? "TBD" : club.getName(), "badge-name");
    }

    // ---- image files ------------------------------------------------------------------------------

    private static Optional<String> findImage(String id) {
        for (String ext : EXTENSIONS) {
            Path local = Path.of("badges", id + ext);
            if (Files.isRegularFile(local)) {
                return Optional.of(local.toUri().toString());
            }
            URL bundled = ClubBadge.class.getResource("/badges/" + id + ext);
            if (bundled != null) {
                return Optional.of(bundled.toExternalForm());
            }
        }
        return Optional.empty();
    }

    private static Node image(String url, double size) {
        // Loaded at twice the display size so it stays sharp on high-DPI screens.
        ImageView view = new ImageView(new Image(url, size * 2, size * 2, true, true, true));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        StackPane box = new StackPane(view);
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    // ---- drawn shield -------------------------------------------------------------------------------

    private static Node shield(Club club, double size) {
        Color[] colours = COLOURS.getOrDefault(club.getClubId().toUpperCase(Locale.ROOT), fallback(club.getName()));
        Color primary = colours[0];
        Color secondary = colours[1];

        double w = size * 0.86;
        double h = size;
        SVGPath body = new SVGPath();
        body.setContent(shieldPath(w, h));
        body.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, primary.deriveColor(0, 1, 1.12, 1)), new Stop(1, primary.deriveColor(0, 1, 0.88, 1))));
        body.setStroke(secondary);
        body.setStrokeWidth(Math.max(1.5, size * 0.07));

        SVGPath band = new SVGPath(); // a diagonal sash in the second colour
        band.setContent(String.format(Locale.ROOT, "M %.1f %.1f L %.1f %.1f L %.1f %.1f L %.1f %.1f Z",
                w * 0.62, 0.0, w * 0.80, 0.0, w * 0.28, h * 0.92, w * 0.12, h * 0.80));
        band.setFill(secondary.deriveColor(0, 1, 1, 0.35));
        SVGPath clip = new SVGPath();
        clip.setContent(shieldPath(w, h));
        Pane sashLayer = new Pane(band); // plain Pane keeps the path where the clip expects it
        sashLayer.setClip(clip);
        sashLayer.setPrefSize(w, h);
        sashLayer.setMaxSize(w, h);

        String code = club.getClubId().replaceAll("[^A-Za-z0-9]", "");
        code = code.length() > 3 ? code.substring(0, 3) : code;
        Label text = new Label(code.toUpperCase(Locale.ROOT));
        text.setFont(Font.font("Segoe UI", FontWeight.EXTRA_BOLD, size * (code.length() > 2 ? 0.27 : 0.33)));
        text.setTextFill(readableOn(primary));
        text.setTranslateY(-size * 0.04);

        StackPane badge = new StackPane(body, sashLayer, text);
        badge.setMinSize(size, size);
        badge.setPrefSize(size, size);
        badge.setMaxSize(size, size);
        badge.setEffect(new DropShadow(size * 0.12, 0, size * 0.03, Color.rgb(15, 23, 42, 0.25)));
        return badge;
    }

    private static String shieldPath(double w, double h) {
        return String.format(Locale.ROOT,
                "M 0 %.1f Q %.1f 0 %.1f 0 Q %.1f 0 %.1f %.1f L %.1f %.1f Q %.1f %.1f %.1f %.1f Q %.1f %.1f 0 %.1f Z",
                h * 0.10, w * 0.5, w * 0.5, w * 0.5, w, h * 0.10,
                w, h * 0.52, w, h * 0.82, w * 0.5, h, 0.0, h * 0.82, h * 0.52);
    }

    private static Node placeholder(double size) {
        Label q = new Label("?");
        q.setFont(Font.font("Segoe UI", FontWeight.BOLD, size * 0.45));
        q.setTextFill(Color.web("#94a3b8"));
        StackPane p = new StackPane(q);
        p.setMinSize(size, size);
        p.setPrefSize(size, size);
        p.setStyle("-fx-background-color: #eef2f7; -fx-background-radius: " + size / 2 + ";");
        return p;
    }

    /** White or dark text, whichever reads better on the colour. */
    private static Color readableOn(Color c) {
        double luminance = 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
        return luminance > 0.6 ? Color.web("#0f172a") : Color.WHITE;
    }

    /** A stable colour pair for clubs that are not in club_colours.csv. */
    private static Color[] fallback(String name) {
        double hue = Math.abs((name == null ? "" : name).hashCode()) % 360;
        return new Color[]{Color.hsb(hue, 0.65, 0.70), Color.WHITE};
    }

    private static Map<String, Color[]> loadColours() {
        Map<String, Color[]> map = new HashMap<>();
        try (InputStream in = ClubBadge.class.getResourceAsStream("/data/club_colours.csv")) {
            if (in == null) {
                return map;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split(",");
                if (p.length >= 3) {
                    map.put(p[0].trim().toUpperCase(Locale.ROOT),
                            new Color[]{Color.web(p[1].trim()), Color.web(p[2].trim())});
                }
            }
        } catch (Exception e) {
            // badges fall back to generated colours
        }
        return map;
    }
}
