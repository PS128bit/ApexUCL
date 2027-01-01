package com.apexucl.ui;

import com.apexucl.bl.domain.ConstraintViolation;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.ValidationReport;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

/** UC-05 Validate Fixture Constraints & Country Protection. */
final class ComplianceView extends ModuleView {

    private final Button run = Ui.primary("Run Compliance & Validation Audit", this::runAudit);
    private final Label result = Ui.banner("No audit has been run in this session yet.", "banner-info");
    private final VBox rules = new VBox(6);
    private final TableView<ConstraintViolation> violations = new TableView<>();

    ComplianceView(MainShell shell) {
        super(shell);
    }

    @Override
    String subtitle() {
        return "UC-05 · Country protection, at most 2 opponents per foreign association, 4 home + 4 away for every club";
    }

    @Override
    protected Node build() {
        violations.getColumns().add(Ui.col("Rule", ConstraintViolation::getViolationType, 190));
        violations.getColumns().add(Ui.col("Clash", ConstraintViolation::getDescription, 520));
        violations.getColumns().add(Ui.col("Fixture", v -> v.getFixture() == null ? "-" : v.getFixture().getFixtureId()
                + "  " + v.getFixture(), 300));
        violations.setPlaceholder(new Label("No violations."));
        violations.setPrefHeight(360);
        violations.setRowFactory(t -> {
            TableRow<ConstraintViolation> row = new TableRow<>();
            row.itemProperty().addListener((o, a, b) -> {
                row.getStyleClass().remove("row-violation");
                if (b != null) {
                    row.getStyleClass().add("row-violation");
                }
            });
            return row;
        });
        VBox top = Ui.card(null, "The audit checks all 144 fixtures against every registered rule. Approved schedules "
                + "keep a copy of each report in the database.", Ui.row(10, run), result);
        VBox rulesCard = Ui.card("Rules checked", null, rules);
        VBox table = Ui.card("Flagged clashes", null, violations);
        return Ui.page(top, Ui.row(16, rulesCard), table);
    }

    @Override
    void refresh() {
        FixtureSchedule s = app().fixtures().getSchedule();
        run.setDisable(s == null);
        ValidationReport r = app().fixtures().getLastReport();
        if (s == null) {
            show("Generate a schedule (UC-04) before running the audit.", "banner-warning");
        } else if (r == null) {
            show("Ready to audit " + s.getTotalFixtures() + " fixtures (" + (s.isApproved() ? "approved" : "draft")
                    + " schedule " + s.getScheduleId() + ").", "banner-info");
        }
        render(r);
    }

    private void runAudit() {
        FixtureSchedule s = app().fixtures().getSchedule();
        render(app().fixtures().runComplianceAudit(s == null ? null : s.getScheduleId()));
    }

    private void render(ValidationReport r) {
        rules.getChildren().clear();
        if (r == null) {
            violations.setItems(FXCollections.observableArrayList());
            rules.getChildren().add(Ui.hint("Country protection  ·  Foreign association limit (max 2)  ·  Home/away balance (4 + 4)"));
            return;
        }
        show(r.getSummary() + "   (report " + r.getReportId() + ", " + Ui.dateTime(r.getRunOn()) + ")",
                r.isCompliant() ? "banner-success" : "banner-danger");
        for (String rule : r.getRulesChecked()) {
            long count = r.getViolations().stream().filter(v -> matches(rule, v.getViolationType())).count();
            rules.getChildren().add(Ui.row(10, Ui.label(count == 0 ? "✓" : "✗", count == 0 ? "step-done" : "error-text"),
                    new Label(rule), Ui.grow(), Ui.chip(count == 0 ? "Pass" : count + " clash(es)",
                            count == 0 ? "chip-success" : "chip-danger")));
        }
        violations.setItems(FXCollections.observableArrayList(r.getViolations()));
    }

    private static boolean matches(String ruleName, String type) {
        String key = ruleName.toUpperCase().replace(' ', '_').replace('/', '_');
        return key.startsWith(type.substring(0, Math.min(8, type.length())));
    }

    private void show(String text, String variant) {
        result.setText(text);
        result.getStyleClass().setAll("label", "banner", variant);
    }
}
