package com.apexucl.db;

import com.apexucl.bl.domain.ConstraintViolation;
import com.apexucl.bl.domain.ValidationReport;

import java.sql.PreparedStatement;

/** Pure Fabrication: stores compliance audit reports (UC-05). */
public class ValidationReportRepository extends JdbcRepository {

    public ValidationReportRepository(DatabaseConnection db) {
        super(db);
    }

    /** Saves the report and its violations; only possible for a schedule that is in the database. */
    public void save(ValidationReport report) {
        db().inTransaction("Saving the compliance report", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO validation_reports (report_id, schedule_id, run_on, is_compliant, violation_count) "
                            + "VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, report.getReportId());
                ps.setString(2, report.getSchedule().getScheduleId());
                setDateTime(ps, 3, report.getRunOn());
                ps.setBoolean(4, report.isCompliant());
                ps.setInt(5, report.getViolationCount());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO constraint_violations (report_id, violation_type, description, fixture_id) "
                            + "VALUES (?, ?, ?, ?)")) {
                for (ConstraintViolation v : report.getViolations()) {
                    ps.setString(1, report.getReportId());
                    ps.setString(2, v.getViolationType());
                    String text = v.getDescription();
                    ps.setString(3, text.length() > 255 ? text.substring(0, 255) : text);
                    setText(ps, 4, v.getFixture() == null ? null : v.getFixture().getFixtureId());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }
}
