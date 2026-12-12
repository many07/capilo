package com.capilo.auth;

import com.capilo.common.ApiExceptions;
import com.capilo.common.DominicanPhone;
import java.util.Locale;
import java.util.regex.Pattern;

/** Shared validation for account data, with Spanish messages (spec 003, research §9). */
public final class Credentials {

    static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MIN_FULL_NAME = 2;
    private static final int MAX_FULL_NAME = 120;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern CEDULA = Pattern.compile("\\d{11}");
    private static final Pattern PASSPORT = Pattern.compile("[A-Z0-9]{6,20}");
    private static final Pattern USERNAME = Pattern.compile("^[a-z][a-z0-9._]{2,29}$");
    private static final Pattern RNC = Pattern.compile("\\d{9}|\\d{11}");

    static final String INVALID_USERNAME =
            "El usuario debe tener de 3 a 30 caracteres: letras, números, punto o guion bajo, y empezar con una letra.";
    static final String USERNAME_TAKEN = "Ese nombre de usuario ya está en uso.";

    static final String INVALID_PHONE = "Escribe un teléfono dominicano de 10 dígitos (809, 829 u 849).";

    private Credentials() {
    }

    static String requireFullName(String fullName) {
        String trimmed = fullName == null ? "" : fullName.trim();
        if (trimmed.length() < MIN_FULL_NAME || trimmed.length() > MAX_FULL_NAME) {
            throw ApiExceptions.invalid("fullName", "Escribe tu nombre completo.");
        }
        return trimmed;
    }

    /** Returns the username trimmed and in lowercase (spec 004, RF-04). */
    static String requireUsername(String username) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(normalized).matches()) {
            throw ApiExceptions.invalid("username", INVALID_USERNAME);
        }
        return normalized;
    }

    static String requirePhone(String phone) {
        String normalized = DominicanPhone.normalize(phone);
        if (normalized == null) {
            throw ApiExceptions.invalid("phone", INVALID_PHONE);
        }
        return normalized;
    }

    static String requireEmail(String email) {
        String normalized = AppUser.normalizeEmail(email);
        if (normalized == null || normalized.length() > MAX_EMAIL_LENGTH || !EMAIL.matcher(normalized).matches()) {
            throw ApiExceptions.invalid("email", "Ingresa un correo válido.");
        }
        return normalized;
    }

    static AppUser.DocumentType requireDocumentType(String type) {
        try {
            return AppUser.DocumentType.valueOf(type == null ? "" : type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiExceptions.invalid("documentType", "Elige cédula o pasaporte.");
        }
    }

    /** Returns the normalized document number: cédula without spaces or dashes, passport in uppercase. */
    static String requireDocument(AppUser.DocumentType type, String number) {
        String raw = number == null ? "" : number;
        if (type == AppUser.DocumentType.CEDULA) {
            String digits = raw.replaceAll("[\\s-]", "");
            if (!CEDULA.matcher(digits).matches()) {
                throw ApiExceptions.invalid("documentNumber", "La cédula debe tener 11 dígitos.");
            }
            return digits;
        }
        String passport = raw.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        if (!PASSPORT.matcher(passport).matches()) {
            throw ApiExceptions.invalid("documentNumber", "El pasaporte debe tener de 6 a 20 letras o números.");
        }
        return passport;
    }

    static void requirePassword(String field, String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw ApiExceptions.invalid(field, "La contraseña debe tener al menos 8 caracteres.");
        }
    }

    /** Returns the RNC as digits, or null when empty; 9 or 11 digits otherwise. */
    public static String normalizeRnc(String rnc) {
        String digits = rnc == null ? "" : rnc.replaceAll("[\\s-]", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (!RNC.matcher(digits).matches()) {
            throw ApiExceptions.invalid("rnc", "El RNC debe tener 9 u 11 dígitos.");
        }
        return digits;
    }
}
