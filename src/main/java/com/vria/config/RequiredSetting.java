package com.vria.config;

/**
 * Falla al arrancar si falta una variable de entorno obligatoria. Sin esta comprobación,
 * Spring dejaría el texto "${VARIABLE}" como valor y el error aparecería en la primera petición.
 */
public final class RequiredSetting {

    private RequiredSetting() {
    }

    public static String require(String value, String environmentVariable) {
        if (value == null || value.isBlank() || value.startsWith("${")) {
            throw new IllegalStateException("Falta la variable de entorno obligatoria " + environmentVariable);
        }
        return value;
    }
}
