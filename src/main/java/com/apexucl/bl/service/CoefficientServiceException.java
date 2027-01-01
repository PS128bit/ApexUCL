package com.apexucl.bl.service;

/** UC-02 extension 4a: the coefficient could not be fetched. */
public class CoefficientServiceException extends RuntimeException {

    public CoefficientServiceException(String message) {
        super(message);
    }

    public CoefficientServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
