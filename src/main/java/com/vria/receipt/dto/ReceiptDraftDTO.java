package com.vria.receipt.dto;

import com.vria.receipt.enums.ReceiptStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Borrador leído por la IA, para que el usuario lo revise y complete. No es una transferencia.
 * Cualquier dato leído puede ser null.
 */
public record ReceiptDraftDTO(
        UUID receiptId,
        ReceiptStatus status,
        BigDecimal amount,
        String currency,
        LocalDate date,
        String reference,
        String bank,
        String destination,
        BigDecimal confidence,
        boolean requiresReview,
        List<String> warnings
) {
}
