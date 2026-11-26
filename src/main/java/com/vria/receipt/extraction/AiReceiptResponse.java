package com.vria.receipt.extraction;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

/** Contrato de respuesta de {@code POST /extract}. Cualquier dato leído puede llegar en null. */
@JsonIgnoreProperties(ignoreUnknown = true)
record AiReceiptResponse(
        BigDecimal monto,
        String moneda,
        String fecha,
        String referencia,
        String banco,
        String destino,
        BigDecimal confianza,
        @JsonProperty("requiere_revision") Boolean requiereRevision,
        List<String> advertencias
) {

    // El contenido de un comprobante no debe terminar en logs
    @Override
    public String toString() {
        return "AiReceiptResponse[oculto]";
    }
}
