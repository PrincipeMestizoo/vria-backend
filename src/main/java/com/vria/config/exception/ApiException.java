package com.vria.config.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Error de negocio que conoce el código HTTP con el que debe responderse.
 * El mensaje llega tal cual al cliente: no debe incluir claves, URLs firmadas ni datos de comprobantes.
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
