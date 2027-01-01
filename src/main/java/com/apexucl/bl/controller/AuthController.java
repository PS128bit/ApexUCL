package com.apexucl.bl.controller;

import com.apexucl.bl.domain.UserAccount;
import com.apexucl.bl.domain.UserRole;
import com.apexucl.bl.service.PasswordHasher;
import com.apexucl.db.UserRepository;

/**
 * Controller (GRASP) for UC-01 Authenticate System User.
 * Receives the SSD system operations launchApplication() and login().
 */
public class AuthController {

    private final UserRepository userRepo;
    private final PasswordHasher hasher;
    private UserAccount currentUser;

    public AuthController(UserRepository userRepo, PasswordHasher hasher) {
        this.userRepo = userRepo;
        this.hasher = hasher;
    }

    /** UC-01 step 1: the application starts with nobody signed in. */
    public void launchApplication() {
        currentUser = null;
    }

    /** UC-01 steps 3-5: checks the credentials and returns the role whose dashboard is loaded. */
    public UserRole login(String userId, String password) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Enter your user ID.");
        }
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Enter your password.");
        }
        UserAccount u = userRepo.findById(userId.trim());                    // 2.1
        if (u == null) {
            throw new AuthenticationException("Invalid user ID or password.", false); // 4a
        }
        if (u.isLocked()) {
            throw new AuthenticationException("This account is locked after "
                    + UserAccount.MAX_FAILED_ATTEMPTS + " failed attempts. Contact technical support.", true); // 4b
        }
        String h = hasher.hash(password);                                      // 2.2
        if (!u.verifyPassword(h)) {                                            // 2.3
            u.recordFailedAttempt();                                           // 2.5
            userRepo.save(u);
            if (u.isLocked()) {
                throw new AuthenticationException("Too many failed attempts - the account is now locked. "
                        + "Contact technical support.", true);
            }
            throw new AuthenticationException("Invalid user ID or password. " + u.getRemainingAttempts()
                    + " attempt(s) left before the account locks.", false);
        }
        u.resetFailedAttempts();
        userRepo.save(u);
        currentUser = u;
        return u.getRole();                                                    // 2.4
    }

    /** Support action for UC-01 extension 4b (Demo Tools, Admin only). */
    public void unlockAllAccounts() {
        userRepo.unlockAll();
    }

    public void logout() {
        currentUser = null;
    }

    public UserAccount getCurrentUser() {
        return currentUser;
    }
}
