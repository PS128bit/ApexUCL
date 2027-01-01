package com.apexucl.bl.controller;

/** UC-01 extensions 4a (invalid credentials) and 4b (account locked). */
public class AuthenticationException extends RuntimeException {

    private final boolean locked;

    public AuthenticationException(String message, boolean locked) {
        super(message);
        this.locked = locked;
    }

    public boolean isLocked() {
        return locked;
    }
}
