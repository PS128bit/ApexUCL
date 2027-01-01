package com.apexucl.bl.service;

/**
 * Source of official 5-year UEFA club coefficients (UC-02 steps 4-5).
 * Protected Variations: the rest of the system does not care where the value comes from.
 */
public interface CoefficientService {

    /**
     * @throws CoefficientServiceException when the service is unreachable or has no record
     *         (UC-02 extension 4a: the Admin then enters the coefficient manually)
     */
    double getCoefficient(String name, String countryCode);
}
