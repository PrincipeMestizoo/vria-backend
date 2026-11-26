package com.vria.receipt.mapper;

import com.vria.receipt.dto.ReceiptDTO;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.model.Receipt;
import com.vria.users.model.User;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Conversiones del módulo de comprobantes.
 */
@Component
public class ReceiptMapper {

    public ReceiptDTO toDTO(Receipt receipt) {
        return new ReceiptDTO(receipt.getIdReceipt(), receipt.getStatus(), receipt.getUploadedAt());
    }

    public Receipt toEntity(String publicId, User uploader, ReceiptFileType type, String contentHash,
                            long sizeBytes, Instant uploadedAt) {
        return Receipt.builder()
                .publicId(publicId)
                .uploadedBy(uploader)
                .status(ReceiptStatus.SUBIDO)
                .uploadedAt(uploadedAt)
                .contentHash(contentHash)
                .fileType(type)
                .sizeBytes(sizeBytes)
                .build();
    }
}
