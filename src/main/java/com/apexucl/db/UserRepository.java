package com.apexucl.db;

import com.apexucl.bl.domain.MatchOfficial;
import com.apexucl.bl.domain.TournamentAdmin;
import com.apexucl.bl.domain.UserAccount;
import com.apexucl.bl.domain.UserRole;

import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Pure Fabrication: reads and updates the user_accounts table (UC-01). */
public class UserRepository extends JdbcRepository {

    public UserRepository(DatabaseConnection db) {
        super(db);
    }

    /** UC-01 step 2.1: returns the account or null when the user ID is unknown. */
    public UserAccount findById(String userId) {
        String sql = "SELECT user_id, username, password_hash, user_role, department, official_role, "
                + "failed_attempts, is_locked FROM user_accounts WHERE user_id = ?";
        return db().query("Looking up user " + userId, c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    String id = rs.getString("user_id");
                    String name = rs.getString("username");
                    String hash = rs.getString("password_hash");
                    int failed = rs.getInt("failed_attempts");
                    boolean locked = rs.getBoolean("is_locked");
                    // The stored role decides which subclass is rebuilt (persistence boundary only).
                    return switch (UserRole.valueOf(rs.getString("user_role"))) {
                        case ADMIN -> new TournamentAdmin(id, name, hash, failed, locked, rs.getString("department"));
                        case OFFICIAL -> new MatchOfficial(id, name, hash, failed, locked, rs.getString("official_role"));
                    };
                }
            }
        });
    }

    /** Saves the failed-attempt counter and lock flag after a login attempt. */
    public void save(UserAccount user) {
        String sql = "UPDATE user_accounts SET failed_attempts = ?, is_locked = ? WHERE user_id = ?";
        db().inTransaction("Saving user " + user.getUserId(), c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, user.getFailedAttempts());
                ps.setBoolean(2, user.isLocked());
                ps.setString(3, user.getUserId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Admin recovery for UC-01 extension 4b. */
    public void unlockAll() {
        db().inTransaction("Unlocking accounts", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE user_accounts SET failed_attempts = 0, is_locked = 0")) {
                ps.executeUpdate();
            }
            return null;
        });
    }
}
