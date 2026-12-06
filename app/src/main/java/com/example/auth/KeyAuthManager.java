package com.example.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Local cryptographic format and SHA-256 checksum validator for RT ZENE keys.
 * Performs strictly local verification without claiming remote server validation.
 */
public final class KeyAuthManager {

    private static final String LOCAL_SALT = "RTZENE-LOCAL-CHECKSUM-V1";
    private static final Pattern KEY_PATTERN =
            Pattern.compile("^RTZ-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-F0-9]{4}$");
    private static final char[] HEX_CHARS = "0123456789ABCDEF".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final class AuthResult {
        public final boolean valid;
        public final String normalizedKey;
        public final String message;

        public AuthResult(boolean valid, String normalizedKey, String message) {
            this.valid = valid;
            this.normalizedKey = normalizedKey;
            this.message = message;
        }
    }

    private KeyAuthManager() {}

    public static String normalizeKey(String rawInput) {
        if (rawInput == null) {
            return "";
        }
        return rawInput.trim().toUpperCase(Locale.US);
    }

    public static AuthResult verifyKey(String rawInput) {
        String key = normalizeKey(rawInput);
        if (key.isEmpty()) {
            return new AuthResult(false, key, "STATUS: ENTER AN ACTIVATION KEY (RTZ-XXXX-XXXX-XXXX).");
        }
        if (!KEY_PATTERN.matcher(key).matches()) {
            return new AuthResult(
                    false,
                    key,
                    "INVALID FORMAT: EXPECTED RTZ-XXXX-XXXX-XXXX."
            );
        }

        String payload = key.substring(0, 13); // RTZ-XXXX-XXXX
        String suppliedChecksum = key.substring(14, 18);
        String expectedChecksum = computeChecksum(payload);

        if (expectedChecksum.equals(suppliedChecksum)) {
            return new AuthResult(
                    true,
                    key,
                    "LOCAL CHECKSUM VERIFIED: VIP CONSOLE UNLOCKED."
            );
        }
        return new AuthResult(
                false,
                key,
                "INVALID KEY CHECKSUM: USE GET KEY TO GENERATE A LOCAL ACCESS KEY."
        );
    }

    public static String generateLocalAccessKey() {
        String seg1 = randomSegment(4);
        String seg2 = randomSegment(4);
        String payload = "RTZ-" + seg1 + "-" + seg2;
        String checksum = computeChecksum(payload);
        return payload + "-" + checksum;
    }

    private static String randomSegment(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(HEX_CHARS[RANDOM.nextInt(HEX_CHARS.length)]);
        }
        return sb.toString();
    }

    private static String computeChecksum(String payload) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((payload + ":" + LOCAL_SALT).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(4);
            for (int i = 0; i < 2; i++) {
                int v = hash[i] & 0xFF;
                hex.append(HEX_CHARS[v >>> 4]);
                hex.append(HEX_CHARS[v & 0x0F]);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return "0000";
        }
    }
}
