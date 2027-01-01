package com.apexucl.bl.service;

/** The fixture engine could not find a valid schedule. */
public class FixtureGenerationException extends RuntimeException {

    public FixtureGenerationException(String message) {
        super(message);
    }
}
