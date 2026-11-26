package com.vria.receipt.validation;

import com.vria.config.exception.ApiException;
import com.vria.receipt.enums.ReceiptFileType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Valida el archivo antes de enviarlo a cualquier servicio externo.
 */
@Component
public class ReceiptFileValidator {

    public static final long MAX_BYTES = 8L * 1024 * 1024;

    public ReceiptFileType validate(byte[] content) {
        if (content.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El archivo está vacío");
        }
        if (content.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "El comprobante supera el máximo de 8 MB");
        }
        return ReceiptFileType.detect(content).orElseThrow(() -> new ApiException(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formato no soportado. Usa JPG, PNG, WEBP o PDF"));
    }
}
