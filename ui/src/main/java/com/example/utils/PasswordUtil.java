package com.example.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Ma hoa mat khau (SHA-256, dang hex 64 ky tu) theo yeu cau bao mat cua UC02.
 */
public final class PasswordUtil {
    private PasswordUtil() {}

    public static String hash(String rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 khong kha dung", e);
        }
    }

    public static boolean isHashed(String value) {
        return value != null && value.matches("[0-9a-f]{64}");
    }

    /** Bam mat khau neu chua bam (tranh bam 2 lan khi form doc ra roi ghi lai). */
    public static String hashIfNeeded(String value) {
        if (value == null || value.isEmpty() || isHashed(value)) {
            return value;
        }
        return hash(value);
    }
}
