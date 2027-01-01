package com.apexucl.bl.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Pure Fabrication: turns a password into a SHA-256 hash (UC-01 step 4).
 * Passwords are never stored or logged in plain text (UC-01 special requirement).
 */
public class PasswordHasher {

    private static final String PEPPER = "ApexUCL::2025/26::";

    public String hash(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Enter your password.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((PEPPER + password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available on this JVM.", e);
        }
    }
}
