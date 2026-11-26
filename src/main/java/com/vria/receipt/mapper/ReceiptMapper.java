package com.vria.receipt.mapper;

import com.vria.receipt.dto.ReceiptDTO;
import com.vria.receipt.dto.ReceiptDraftDTO;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.model.ExtractedData;
import com.vria.receipt.model.Receipt;
import com.vria.users.model.User;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Conversiones del módulo de comprobantes.
 */
@Component
public class ReceiptMapper {

    public ReceiptDTO toDTO(Receipt receipt) {
        return new ReceiptDTO(receipt.getIdReceipt(), receipt.getStatus(), receipt.getUploadedAt());
    }

    public ReceiptDraftDTO toDraft(Receipt receipt) {
        ExtractedData data = receipt.getExtractedData();
        // Hibernate deja el embebido en null si todas sus columnas están vacías
        if (data == null) {
            return new ReceiptDraftDTO(receipt.getIdReceipt(), receipt.getStatus(), null, null, null, null,
                    null, null, null, true, List.of());
        }
        return new ReceiptDraftDTO(receipt.getIdReceipt(), receipt.getStatus(), data.getAmount(),
                data.getCurrency(), data.getDate(), data.getReference(), data.getBank(),
                data.getDestination(), data.getConfidence(),
                !Boolean.FALSE.equals(data.getRequiresReview()),
                data.getWarnings() == null ? List.of() : data.getWarnings());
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
