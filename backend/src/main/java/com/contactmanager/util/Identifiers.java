package com.contactmanager.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Normalisation helpers so the same email/phone is always stored and looked up in the same form. */
public final class Identifiers {

    private static final Pattern PHONE_NOISE = Pattern.compile("[\\s\\-()]");

    private Identifiers() {
    }

    public static boolean looksLikeEmail(String identifier) {
        return identifier != null && identifier.contains("@");
    }

    /** Lower-cases and trims; returns {@code null} for null/blank input. */
    public static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }

    /** Removes spaces, dashes and brackets; returns {@code null} for null/blank input. */
    public static String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String normalized = PHONE_NOISE.matcher(phone.trim()).replaceAll("");
        return normalized.isEmpty() ? null : normalized;
    }

    /** Safe-to-log version of a login identifier: control characters removed, only the first 2 chars kept. */
    public static String mask(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return "(empty)";
        }
        String cleaned = identifier.replaceAll("\\p{Cntrl}", "_");
        String visible = cleaned.substring(0, Math.min(2, cleaned.length()));
        return visible + "***";
    }
}
