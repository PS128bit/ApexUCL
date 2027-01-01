package com.apexucl.bl.domain;

/** UC-02 extension 7a: the club is already registered. Carries the existing club so the UI can offer an update. */
public class DuplicateClubException extends RuntimeException {

    private final transient Club existing;

    public DuplicateClubException(Club existing) {
        super(existing.getName() + " is already registered.");
        this.existing = existing;
    }

    public Club getExisting() {
        return existing;
    }
}
