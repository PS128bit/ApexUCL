package com.apexucl.bl.domain;

import java.util.List;

/**
 * A person who can sign in to ApexUCL (UC-01).
 *
 * Information Expert: the account checks its own password hash and counts its
 * own failed attempts. Polymorphism: each subclass overrides getRole(),
 * getPermittedModules() and getDashboardTitle(), so the UI builds the right
 * dashboard without ever checking which kind of user signed in.
 */
public abstract class UserAccount {

    /** UC-01 extension 4b: the account locks after this many failed attempts. */
    public static final int MAX_FAILED_ATTEMPTS = 3;

    private final String userId;
    private final String username;
    private final String passwordHash;
    private int failedAttempts;
    private boolean isLocked;

    protected UserAccount(String userId, String username, String passwordHash,
                          int failedAttempts, boolean isLocked) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID is required.");
        }
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.failedAttempts = failedAttempts;
        this.isLocked = isLocked;
    }

    /** UC-01 step 4: compares the stored hash with the hash of the entered password. */
    public boolean verifyPassword(String hash) {
        return passwordHash != null && passwordHash.equals(hash);
    }

    /** UC-01 extensions 4a/4b: counts a failed attempt and locks the account on the third. */
    public void recordFailedAttempt() {
        failedAttempts++;
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            isLocked = true;
        }
    }

    /** Called after a successful login. */
    public void resetFailedAttempts() {
        failedAttempts = 0;
    }

    public int getRemainingAttempts() {
        return Math.max(0, MAX_FAILED_ATTEMPTS - failedAttempts);
    }

    // ---- polymorphic behaviour -------------------------------------------------

    /** The role this kind of account represents. */
    public abstract UserRole getRole();

    /** The console modules this kind of account may open, in sidebar order. */
    public abstract List<AppModule> getPermittedModules();

    /** Heading shown on the dashboard after login. */
    public abstract String getDashboardTitle();

    // ---- accessors ---------------------------------------------------------------

    public String getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public int getFailedAttempts() { return failedAttempts; }
    public boolean isLocked() { return isLocked; }
}
