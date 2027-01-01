package com.apexucl.bl.domain;

import java.util.Objects;

/** A UEFA member association, e.g. ENG - England. Used for country protection. */
public class NationalAssociation {

    private final String code;
    private final String name;

    public NationalAssociation(String code, String name) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Association code is required.");
        }
        this.code = code.trim().toUpperCase();
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    @Override
    public boolean equals(Object o) {
        return o instanceof NationalAssociation other && code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }

    @Override
    public String toString() {
        return code + " - " + name;
    }
}
