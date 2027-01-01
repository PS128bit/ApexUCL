package com.apexucl.bl.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Adapter (GoF) / Indirection (GRASP) in front of the external UEFA coefficient service.
 *
 * There is no public UEFA API, so the adapter reads a cached copy of the official
 * 2025/26 coefficient list shipped with the app (data/uefa_coefficient_feed.csv).
 * Swapping in a real REST client only means writing another CoefficientService.
 */
public class UEFACoefficientAdapter implements CoefficientService {

    private static final String FEED = "/data/uefa_coefficient_feed.csv";

    private final Map<String, Double> coefficients = new HashMap<>();
    private final String loadError;

    public UEFACoefficientAdapter() {
        this.loadError = requestFeed();
    }

    /** UC-02 step 4.1: requests the coefficient list from the (cached) service. */
    private String requestFeed() {
        try (InputStream in = UEFACoefficientAdapter.class.getResourceAsStream(FEED)) {
            if (in == null) {
                return "The UEFA coefficient service is unreachable.";
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split(",");
                if (p.length < 3) {
                    continue;
                }
                double value = Double.parseDouble(p[2].trim());
                coefficients.put(key(p[0], p[1]), value);
                for (int i = 3; i < p.length; i++) { // optional aliases, e.g. "Inter"
                    coefficients.put(key(p[i], p[1]), value);
                }
            }
            return null;
        } catch (IOException | NumberFormatException e) {
            return "The UEFA coefficient feed could not be read: " + e.getMessage();
        }
    }

    @Override
    public double getCoefficient(String name, String countryCode) {
        if (loadError != null) {
            throw new CoefficientServiceException(loadError);
        }
        if (name == null || name.isBlank() || countryCode == null || countryCode.isBlank()) {
            throw new IllegalArgumentException("Enter the club name and choose its association first.");
        }
        Double value = coefficients.get(key(name, countryCode));
        if (value == null) {
            throw new CoefficientServiceException("UEFA has no coefficient on record for '" + name.trim()
                    + "' (" + countryCode + "). Enter it manually.");
        }
        return value;
    }

    private static String key(String name, String countryCode) {
        return name.trim().toLowerCase(Locale.ROOT) + "|" + countryCode.trim().toUpperCase(Locale.ROOT);
    }
}
