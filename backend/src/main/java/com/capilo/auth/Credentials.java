package com.capilo.auth;

import com.capilo.common.ApiExceptions;
import java.util.regex.Pattern;

/** Shared validation for emails and passwords, with Spanish messages. */
final class Credentials {

    static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private Credentials() {
    }

    static String requireEmail(String email) {
        String normalized = AppUser.normalizeEmail(email);
        if (normalized == null || normalized.length() > MAX_EMAIL_LENGTH || !EMAIL.matcher(normalized).matches()) {
            throw ApiExceptions.invalid("email", "Ingresa un correo válido.");
        }
        return normalized;
    }

    static void requirePassword(String field, String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw ApiExceptions.invalid(field, "La contraseña debe tener al menos 8 caracteres.");
        }
    }
}
