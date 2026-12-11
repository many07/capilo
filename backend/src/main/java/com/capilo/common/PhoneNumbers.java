package com.capilo.common;

import java.util.regex.Pattern;

/**
 * Phone validation (research §10): an optional leading "+" and 7 to 15 digits. Spaces, dashes,
 * dots and parentheses are accepted as separators (e.g. "809-555-1234") and removed.
 */
public final class PhoneNumbers {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s\\-.()]");
    private static final Pattern VALID = Pattern.compile("\\+?\\d{7,15}");

    private PhoneNumbers() {
    }

    /** Returns the normalized number, or null when it is not valid. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String compact = SEPARATORS.matcher(raw.trim()).replaceAll("");
        return VALID.matcher(compact).matches() ? compact : null;
    }

    public static boolean isValid(String raw) {
        return normalize(raw) != null;
    }
}
