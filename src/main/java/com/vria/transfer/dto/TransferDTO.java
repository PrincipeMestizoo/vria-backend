package com.vria.transfer.dto;

import com.vria.transfer.enums.TransferOrigin;
import com.vria.transfer.enums.TransferStatus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

public record TransferDTO(
        Long idTransfer,

        @NotNull(message = "El monto es obligatorio")
        @Positive(message = "El monto debe ser mayor a cero")
        @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 12 enteros y 2 decimales")
        BigDecimal amount,

        @NotBlank(message = "El destino es obligatorio")
        @Size(max = 150, message = "El destino admite máximo 150 caracteres")
        String destination,

        @NotNull(message = "La fecha de la transferencia es obligatoria")
        LocalDateTime dateTransfer,

        @NotBlank(message = "El nombre del cliente es obligatorio")
        @Size(max = 150, message = "El nombre del cliente admite máximo 150 caracteres")
        String nameClient,

        @NotBlank(message = "El banco es obligatorio")
        @Size(max = 100, message = "El banco admite máximo 100 caracteres")
        String bank,

        @NotBlank(message = "La referencia es obligatoria")
        @Size(max = 100, message = "La referencia admite máximo 100 caracteres")
        String reference,

        // Opcional: COP si no llega
        @Pattern(regexp = "\\s*|[A-Za-z]{3}", message = "La moneda debe ser un código de 3 letras, por ejemplo COP")
        String currency,

        // Opcional: comprobante subido previamente por el mismo usuario
        UUID receiptId,

        // Solo lectura: el servidor ignora lo que envíe el cliente
        TransferStatus status,
        TransferOrigin origin,
        Instant createdAt,
        Long idUser,
        String nameUser
) {

    private static final String DEFAULT_CURRENCY = "COP";

    public String currencyOrDefault() {
        return currency == null || currency.isBlank() ? DEFAULT_CURRENCY : currency.toUpperCase(Locale.ROOT);
    }
}
