package com.capilo.business;

import java.text.Normalizer;
import java.util.Locale;

/** Builds the unique public identifier of a business from its name (research §7). */
public final class SlugGenerator {

    private static final int MAX_BASE_LENGTH = 120;

    private SlugGenerator() {
    }

    /** "Salón Luna" → "salon-luna"; adds "-2", "-3"... when the slug is taken. */
    public static String uniqueSlug(String name) {
        String base = slugify(name);
        String candidate = base;
        int suffix = 2;
        while (Business.count("slug", candidate) > 0) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    static String slugify(String name) {
        String ascii = Normalizer.normalize(name == null ? "" : name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (ascii.length() > MAX_BASE_LENGTH) {
            ascii = ascii.substring(0, MAX_BASE_LENGTH).replaceAll("-+$", "");
        }
        return ascii.isEmpty() ? "negocio" : ascii;
    }
}
