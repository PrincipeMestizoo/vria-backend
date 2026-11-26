package com.vria.receipt.service;

import com.vria.receipt.dto.ReceiptDraftDTO;
import com.vria.receipt.enums.ReceiptFileType;

/**
 * Resultado de solicitar una extracción: o ya existe un borrador, o se reservó el turno para llamar a la IA.
 */
public record ExtractionTicket(ReceiptDraftDTO draft, String publicId, ReceiptFileType fileType) {

    static ExtractionTicket alreadyDone(ReceiptDraftDTO draft) {
        return new ExtractionTicket(draft, null, null);
    }

    static ExtractionTicket claimed(String publicId, ReceiptFileType fileType) {
        return new ExtractionTicket(null, publicId, fileType);
    }

    boolean hasDraft() {
        return draft != null;
    }
}
