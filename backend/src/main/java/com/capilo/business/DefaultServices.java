package com.capilo.business;

import java.util.List;

/**
 * Services pre-loaded in "Agrega tu negocio" (spec 003, CA-09): the usual salon services with the
 * maximum of each duration range and no price. Not stored; the person edits the list before saving.
 */
public final class DefaultServices {

    public record DefaultService(String name, int durationMinutes) {
    }

    public static final List<DefaultService> LIST = List.of(
            new DefaultService("Lavado de cabello", 15),
            new DefaultService("Lavado y secado con blower", 60),
            new DefaultService("Lavado, rolos y secado", 90),
            new DefaultService("Lavado, blower y plancha", 90),
            new DefaultService("Secado con blower", 45),
            new DefaultService("Planchado", 40),
            new DefaultService("Ondas con tenaza", 60),
            new DefaultService("Definición de rizos", 90),
            new DefaultService("Peinado sencillo", 30),
            new DefaultService("Peinado para eventos", 90),
            new DefaultService("Peinado de novia", 120));

    private DefaultServices() {
    }
}
