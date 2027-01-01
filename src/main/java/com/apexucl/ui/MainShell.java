package com.apexucl.ui;

import com.apexucl.bl.AppServices;
import com.apexucl.bl.domain.AppModule;
import com.apexucl.bl.domain.UserAccount;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The console frame: sidebar, header and content area. The sidebar shows exactly
 * the modules the signed-in account permits (UserAccount.getPermittedModules(),
 * overridden per subclass), so there is no role check here.
 */
final class MainShell {

    private static final Map<AppModule, Function<MainShell, ModuleView>> SCREENS = new EnumMap<>(AppModule.class);

    static {
        SCREENS.put(AppModule.DASHBOARD, DashboardView::new);
        SCREENS.put(AppModule.CLUBS, ClubsView::new);
        SCREENS.put(AppModule.POTS, PotsView::new);
        SCREENS.put(AppModule.FIXTURES, FixturesView::new);
        SCREENS.put(AppModule.COMPLIANCE, ComplianceView::new);
        SCREENS.put(AppModule.MATCHDAY, MatchdayView::new);
        SCREENS.put(AppModule.DISCIPLINE, DisciplineView::new);
        SCREENS.put(AppModule.STANDINGS, StandingsView::new);
        SCREENS.put(AppModule.KNOCKOUT, KnockoutView::new);
        SCREENS.put(AppModule.BRACKET, BracketView::new);
        SCREENS.put(AppModule.DEMO_TOOLS, DemoToolsView::new);
    }

    private final ApexUCLApp app;
    private final Map<AppModule, ModuleView> views = new EnumMap<>(AppModule.class);
    private final Map<AppModule, Button> navButtons = new EnumMap<>(AppModule.class);
    private final BorderPane frame = new BorderPane();
    private final Label pageTitle = Ui.label("", "page-title");
    private final Label pageSub = Ui.label("", "page-sub");
    private final Label stageChip = Ui.chip("", null);
    private AppModule current;

    MainShell(ApexUCLApp app) {
        this.app = app;
    }

    Parent build() {
        UserAccount user = AppServices.get().auth().getCurrentUser();

        VBox sidebar = new VBox(4);
        sidebar.getStyleClass().add("sidebar");
        Node logo = ClubBadge.competitionMark(34);
        Label brand = Ui.label("ApexUCL", "brand-title");
        sidebar.getChildren().addAll(logo == null ? brand : Ui.row(10, logo, brand),
                Ui.label("Champions League " + AppServices.get().tournament().getSeason(), "brand-sub"),
                Ui.label("CONSOLE", "nav-section"));
        int index = 0;
        for (AppModule module : user.getPermittedModules()) {
            Label number = Ui.label(index == 0 ? "" : String.valueOf(index), "nav-index");
            Button b = new Button(module.getTitle(), number);
            b.getStyleClass().add("nav-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> show(module));
            navButtons.put(module, b);
            if (module == AppModule.DEMO_TOOLS) {
                sidebar.getChildren().add(Ui.label("PRESENTATION", "nav-section"));
            }
            sidebar.getChildren().add(b);
            index++;
        }
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        sidebar.getChildren().addAll(spacer, Ui.label("Muhammad Anas · Aazan M. Mustafa", "brand-sub"));

        Label name = Ui.label(user.getUsername(), "user-name");
        Label role = Ui.label(user.getDashboardTitle(), "user-role");
        VBox who = new VBox(1, name, role);
        who.setAlignment(Pos.CENTER_RIGHT);
        Button logout = Ui.secondary("Sign out", this::logout);
        HBox header = new HBox(14, new VBox(2, pageTitle, pageSub), Ui.grow(), stageChip, who, logout);
        header.getStyleClass().add("header");

        frame.setLeft(sidebar);
        frame.setTop(header);
        show(AppModule.DASHBOARD);
        return frame;
    }

    /** Shows a module, creating its screen on first use. */
    void show(AppModule module) {
        ModuleView view = views.computeIfAbsent(module, m -> SCREENS.get(m).apply(this));
        if (current != null && navButtons.containsKey(current)) {
            navButtons.get(current).getStyleClass().remove("active");
        }
        current = module;
        navButtons.get(module).getStyleClass().add("active");
        pageTitle.setText(module.getTitle());
        pageSub.setText(view.subtitle());
        ScrollPane scroll = new ScrollPane(view.getRoot());
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("scroll-plain");
        VBox content = new VBox(scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        content.getStyleClass().add("content");
        frame.setCenter(content);
        Ui.attempt(view::refresh);
        refreshHeader();
    }

    /** Updates the stage chip in the header. */
    void refreshHeader() {
        stageChip.setText("Stage: " + AppServices.get().tournament().getCurrentStage().name().replace('_', ' '));
    }

    /** After a demo reset every screen is rebuilt from the reloaded tournament. */
    void rebuildAll() {
        views.clear();
        show(current == null ? AppModule.DASHBOARD : current);
    }

    boolean canOpen(AppModule module) {
        return navButtons.containsKey(module);
    }

    private void logout() {
        AppServices.get().auth().logout();
        app.showLogin();
    }
}
