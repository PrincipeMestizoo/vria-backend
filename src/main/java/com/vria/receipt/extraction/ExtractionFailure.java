package com.vria.receipt.extraction;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * Cómo se informa cada fallo del servicio de IA. Un 401 del servicio es un error de configuración
 * entre servidores: nunca se reenvía como 401, porque el frontend cerraría la sesión del usuario.
 */
@Getter
@RequiredArgsConstructor
public enum ExtractionFailure {

    NOT_A_RECEIPT(HttpStatus.UNPROCESSABLE_CONTENT, "El archivo no parece un comprobante de pago."),
    UNSUPPORTED_FORMAT(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "El servicio de lectura no admite este formato."),
    TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "La lectura automática tardó demasiado."),
    UNAVAILABLE(HttpStatus.BAD_GATEWAY, "La lectura automática no está disponible en este momento.");

    private static final String MANUAL_ENTRY_HINT = " Puedes registrar los datos manualmente con este comprobante.";

    private final HttpStatus status;
    private final String reason;

    public String userMessage() {
        return reason + MANUAL_ENTRY_HINT;
    }

    public static ExtractionFailure fromServiceStatus(int serviceStatus) {
        return switch (serviceStatus) {
            case 422 -> NOT_A_RECEIPT;
            case 415 -> UNSUPPORTED_FORMAT;
            case 504 -> TIMEOUT;
            default -> UNAVAILABLE;
        };
    }
}
