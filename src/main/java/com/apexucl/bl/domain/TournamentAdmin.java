package com.apexucl.bl.domain;

import java.util.List;

/** The Tournament Admin: configures clubs, pots, fixtures and the knockout stages. */
public class TournamentAdmin extends UserAccount {

    private final String department;

    public TournamentAdmin(String userId, String username, String passwordHash,
                           int failedAttempts, boolean isLocked, String department) {
        super(userId, username, passwordHash, failedAttempts, isLocked);
        this.department = department;
    }

    @Override
    public UserRole getRole() {
        return UserRole.ADMIN;
    }

    @Override
    public List<AppModule> getPermittedModules() {
        return List.of(AppModule.values()); // every module, demo tools included
    }

    @Override
    public String getDashboardTitle() {
        return "Tournament Governance Console";
    }

    public String getDepartment() {
        return department;
    }
}
