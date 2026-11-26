package com.vria.receipt.dto;

import com.vria.receipt.enums.ReceiptStatus;

import java.time.Instant;
import java.util.UUID;

public record ReceiptDTO(
        UUID receiptId,
        ReceiptStatus status,
        Instant uploadedAt
) {
}
