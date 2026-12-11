package com.capilo.booking;

import com.capilo.common.ApiExceptions;
import com.capilo.common.PhoneNumbers;

/** End-client data required for every booking: name and a valid phone, nothing else (RN-03). */
public record ClientData(String name, String phone) {

    private static final int MAX_NAME = 120;

    /** Validates per data-model.md → Booking.client_name / Booking.client_phone. */
    public static ClientData validate(String rawName, String rawPhone) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > MAX_NAME) {
            throw ApiExceptions.invalid("clientName", "Ingresa el nombre completo (máximo 120 caracteres).");
        }
        String phone = PhoneNumbers.normalize(rawPhone);
        if (phone == null) {
            throw ApiExceptions.invalid("clientPhone", "Ingresa un número de teléfono válido (de 7 a 15 dígitos).");
        }
        return new ClientData(name, phone);
    }
}
