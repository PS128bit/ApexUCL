package com.apexucl.bl.domain;

import java.util.List;

/** A Match Official: records results, match events and disciplinary incidents. */
public class MatchOfficial extends UserAccount {

    private final String officialRole;

    public MatchOfficial(String userId, String username, String passwordHash,
                         int failedAttempts, boolean isLocked, String officialRole) {
        super(userId, username, passwordHash, failedAttempts, isLocked);
        this.officialRole = officialRole;
    }

    @Override
    public UserRole getRole() {
        return UserRole.OFFICIAL;
    }

    @Override
    public List<AppModule> getPermittedModules() {
        return List.of(AppModule.DASHBOARD, AppModule.MATCHDAY,
                AppModule.DISCIPLINE, AppModule.STANDINGS);
    }

    @Override
    public String getDashboardTitle() {
        return "Live Matchday Console";
    }

    public String getOfficialRole() {
        return officialRole;
    }
}
