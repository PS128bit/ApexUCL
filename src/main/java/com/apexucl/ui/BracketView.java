package com.apexucl.ui;

import com.apexucl.bl.controller.KnockoutController;
import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutLeg;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Line;

/** UC-12 Generate Round of 16 Bracket & Progression Tree: R16 > QF > SF > Final. */
final class BracketView extends ModuleView {

    private static final double BOX_W = 218;
    private static final double BOX_H = 74;
    private static final double GAP_Y = 14;
    private static final double COL_GAP = 34;

    private final Label status = Ui.banner("", "banner-info");
    private final Button init = Ui.primary("Initialize Round of 16 Progression Tree", this::initialise);
    private final Button lock = Ui.success("Lock Bracket Paths", this::lockBracket);
    private final Pane tree = new Pane();
    private final ScrollPane treeScroll = new ScrollPane(tree);
    private final HBox champion = new HBox();

    BracketView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-12 · The 8 direct qualifiers meet the 8 play-off winners on fixed paths to the Final (top 8 host leg 2)";
    }

    private KnockoutController ctl() {
        return app().knockout();
    }

    @Override
    protected Node build() {
        champion.getStyleClass().add("champion");
        VBox top = Ui.card(null, null, Ui.row(10, init, lock, Ui.grow(),
                Ui.hint("After locking, click any tie to enter its next leg.")), status);
        // The tree scrolls sideways on narrow windows so the Final is always reachable.
        treeScroll.setFitToHeight(true);
        treeScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        treeScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        treeScroll.setPannable(true);
        treeScroll.getStyleClass().add("scroll-plain");
        VBox treeCard = Ui.card(null, null, treeScroll);
        return Ui.page(top, champion, treeCard);
    }

    @Override
    void refresh() {
        Bracket b = ctl().getBracket();
        boolean playoffsDone = ctl().getPlayoffTies().size() == 8
                && ctl().getPlayoffTies().stream().allMatch(KnockoutTie::isDecided);
        init.setDisable(!playoffsDone || (b != null && b.isLocked()));
        lock.setDisable(b == null || b.isLocked());
        if (!playoffsDone) {
            setStatus("All 8 knockout play-off ties need a winner first (UC-11).", "banner-warning");
        } else if (b == null) {
            setStatus("Play-offs complete. Initialise the Round of 16 tree.", "banner-info");
        } else if (!b.isLocked()) {
            setStatus("Draft bracket below. Review the paths and lock them.", "banner-info");
        } else {
            setStatus("Bracket locked " + (b.getChampion() == null ? "- enter results round by round." : "- the tournament is complete."),
                    "banner-success");
        }
        Club winner = b == null ? null : b.getChampion();
        champion.getChildren().setAll(Ui.label(winner == null ? "" : "★  " + winner.getName()
                + " - UEFA Champions League 2025/26 winners", "champion-label"));
        if (winner != null) {
            champion.getChildren().add(0, ClubBadge.of(winner, 48));
            champion.setSpacing(14);
            champion.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        }
        if (winner != null) {
            champion.getChildren().add(Ui.label("   " + finalScore(b.getTie(Bracket.TOTAL_SLOTS)), "champion-score"));
        }
        champion.setVisible(winner != null);
        champion.setManaged(winner != null);
        draw(b);
    }

    private void draw(Bracket b) {
        tree.getChildren().clear();
        if (b == null) {
            tree.getChildren().add(Ui.hint("No bracket yet."));
            tree.setPrefHeight(40);
            return;
        }
        KnockoutStage[] rounds = {KnockoutStage.R16, KnockoutStage.QF, KnockoutStage.SF, KnockoutStage.FINAL};
        int[] firstSlot = {1, 9, 13, 15};
        int[] count = {8, 4, 2, 1};
        double[][] centres = new double[4][];
        for (int r = 0; r < 4; r++) {
            double x = r * (BOX_W + COL_GAP);
            Label head = Ui.label(rounds[r].getLabel().toUpperCase(), "bracket-round");
            head.relocate(x, 0);
            tree.getChildren().add(head);
            centres[r] = new double[count[r]];
            for (int i = 0; i < count[r]; i++) {
                double y = r == 0 ? 24 + i * (BOX_H + GAP_Y)
                        : (centres[r - 1][2 * i] + centres[r - 1][2 * i + 1]) / 2 - BOX_H / 2;
                centres[r][i] = y + BOX_H / 2;
                KnockoutTie t = b.getTie(firstSlot[r] + i);
                Node box = box(t, b.isLocked(), rounds[r] == KnockoutStage.FINAL);
                box.relocate(x, y);
                tree.getChildren().add(box);
                if (r > 0) {
                    connect(x - COL_GAP, centres[r - 1][2 * i], centres[r - 1][2 * i + 1], x, centres[r][i]);
                }
            }
        }
        tree.setPrefHeight(24 + 8 * (BOX_H + GAP_Y));
        tree.setPrefWidth(4 * BOX_W + 3 * COL_GAP + 8);
        tree.setMinWidth(tree.getPrefWidth());
        treeScroll.setMinHeight(tree.getPrefHeight() + 18); // room for the horizontal scrollbar
    }

    /** e.g. "Final (30 May 2026, Budapest): Liverpool 2 - 1 Paris Saint-Germain (aet)". */
    private static String finalScore(KnockoutTie fin) {
        if (fin == null || fin.getLegs().isEmpty() || !fin.getLeg(1).isPlayed()) {
            return "";
        }
        KnockoutLeg leg = fin.getLeg(1);
        return "Final (" + Ui.date(leg.getKickOff()) + ", Budapest):  " + leg.getHomeClub().getName() + "  "
                + leg.getHomeGoals() + " - " + leg.getAwayGoals() + "  " + leg.getAwayClub().getName()
                + KnockoutView.decider(fin);
    }

    private void connect(double fromX, double y1, double y2, double toX, double yMid) {
        double midX = fromX + COL_GAP / 2;
        for (Line l : new Line[]{new Line(fromX, y1, midX, y1), new Line(fromX, y2, midX, y2),
                new Line(midX, y1, midX, y2), new Line(midX, yMid, toX, yMid)}) {
            l.getStyleClass().add("bracket-line");
            tree.getChildren().add(0, l);
        }
    }

    private Node box(KnockoutTie t, boolean locked, boolean isFinal) {
        VBox box = new VBox(3);
        box.getStyleClass().add("bracket-box");
        if (isFinal) {
            box.getStyleClass().add("bracket-final");
        }
        box.setPrefSize(BOX_W, BOX_H);
        box.setMaxSize(BOX_W, BOX_H);
        if (t == null) {
            return box;
        }
        Club winner = t.getAggregateWinner();
        if (winner != null) {
            box.getStyleClass().add("decided");
        }
        box.getChildren().addAll(clubLine(t.getSeededClub(), winner, t), clubLine(t.getUnseededClub(), winner, t),
                Ui.label(info(t), "hint"));
        if (locked) {
            box.setOnMouseClicked(e -> Ui.attempt(() -> {
                TieDialogs.recordNextLeg(t);
                refresh();
                shell().refreshHeader();
            }));
        }
        return box;
    }

    private static Node clubLine(Club c, Club winner, KnockoutTie t) {
        Label name = Ui.label(c == null ? "To be decided" : c.getName(), c == null ? "bracket-tbd" : "bracket-club");
        if (c != null && c == winner) {
            name.getStyleClass().add("bracket-winner");
        }
        int goals = c == null ? 0 : (c == t.getSeededClub() ? t.getSeededAggregate() : t.getUnseededAggregate());
        boolean played = t.getLegs().stream().anyMatch(l -> l.isPlayed());
        return Ui.row(6, ClubBadge.of(c, 18), name, Ui.grow(), Ui.label(played && c != null ? String.valueOf(goals) : "", "user-name"));
    }

    private static String info(KnockoutTie t) {
        if (t.getAggregateWinner() != null) {
            return (t.getLegCount() == 1 ? "Champions: " : "Through: ") + t.getAggregateWinner().getClubId()
                    + KnockoutView.decider(t);
        }
        if (t.needsDecider()) {
            return "Level - extra time / penalties";
        }
        return t.getLegCount() == 1 ? "Final · " + Ui.dateTime(t.getLeg(1).getKickOff()) + " · Budapest"
                : "Leg 1 " + Ui.date(t.getLeg(1).getKickOff()) + "  ·  Leg 2 " + Ui.date(t.getLeg(2).getKickOff());
    }

    private void initialise() {
        ctl().initializeRound16Tree();
        refresh();
    }

    private void lockBracket() {
        if (Ui.confirm("Lock the bracket paths?", "The Round of 16 pairings and every path to the Final become fixed.", "Lock bracket")) {
            ctl().lockBracket();
            refresh();
            shell().refreshHeader();
        }
    }

    private void setStatus(String text, String variant) {
        status.setText(text);
        status.getStyleClass().setAll("label", "banner", variant);
    }
}
