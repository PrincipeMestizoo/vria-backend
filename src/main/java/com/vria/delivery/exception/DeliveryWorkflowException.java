package com.vria.delivery.exception;

/**
 * Operación que viola las reglas del flujo de domicilios.
 * Se traduce a HTTP 409 (Conflict): la petición es válida, pero choca con el estado actual del recurso.
 */
public class DeliveryWorkflowException extends RuntimeException {

    public DeliveryWorkflowException(String message) {
        super(message);
    }
}
