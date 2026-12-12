package com.capilo.common;

import java.util.regex.Pattern;

/**
 * Phone of a Capilo account (spec 003, research §9): Dominican, 10 digits starting with 809, 829
 * or 849. Accepts spaces, dashes, dots, parentheses and a leading "+1" or "1". Client phones in
 * bookings keep using {@link PhoneNumbers}.
 */
public final class DominicanPhone {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s\\-.()]");
    private static final Pattern VALID = Pattern.compile("(809|829|849)\\d{7}");

    private DominicanPhone() {
    }

    /** Returns the 10 digits, or null when the number is not a valid Dominican phone. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String compact = SEPARATORS.matcher(raw.trim()).replaceAll("");
        if (compact.startsWith("+1")) {
            compact = compact.substring(2);
        } else if (compact.length() == 11 && compact.startsWith("1")) {
            compact = compact.substring(1);
        }
        return VALID.matcher(compact).matches() ? compact : null;
    }
}
