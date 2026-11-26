package com.vria.receipt.service;

import com.vria.config.exception.ApiException;
import com.vria.receipt.dto.ReceiptDraftDTO;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.mapper.ReceiptMapper;
import com.vria.receipt.model.ExtractedData;
import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

/**
 * Pasos transaccionales de la extracción, separados de las llamadas externas.
 * El control de versión de {@link Receipt} garantiza que solo una petición reserve el turno.
 */
@Component
@RequiredArgsConstructor
@Transactional
public class ReceiptExtractionStore {

    /** Pasado este tiempo, una reserva se considera abandonada (p. ej. se reinició el servidor). */
    static final Duration CLAIM_TTL = Duration.ofMinutes(1);

    private final ReceiptRepository receiptRepository;
    private final ReceiptAccess receiptAccess;
    private final ReceiptMapper receiptMapper;
    private final Clock clock;

    public ExtractionTicket claim(UUID idReceipt, Long idUser) {
        Receipt receipt = receiptAccess.findOwned(idReceipt, idUser);
        if (receipt.getStatus() == ReceiptStatus.USADO) {
            throw new ApiException(HttpStatus.CONFLICT, "El comprobante ya se usó en una transferencia");
        }
        if (receipt.getStatus() == ReceiptStatus.EXTRAIDO) {
            return ExtractionTicket.alreadyDone(receiptMapper.toDraft(receipt));
        }
        if (receipt.isExtractionInProgress(clock.instant(), CLAIM_TTL)) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya hay una lectura en curso para este comprobante");
        }
        receipt.startExtraction(clock.instant());
        return ExtractionTicket.claimed(receipt.getPublicId(), receipt.getFileType());
    }

    public ReceiptDraftDTO complete(UUID idReceipt, ExtractedData data) {
        Receipt receipt = find(idReceipt);
        // Mientras la IA respondía, el usuario pudo registrar la transferencia a mano
        if (receipt.getStatus() != ReceiptStatus.SUBIDO) {
            throw new ApiException(HttpStatus.CONFLICT, "El comprobante cambió mientras se leía");
        }
        receipt.completeExtraction(data, clock.instant());
        return receiptMapper.toDraft(receipt);
    }

    public void fail(UUID idReceipt, HttpStatus error) {
        find(idReceipt).failExtraction(error.value());
    }

    private Receipt find(UUID idReceipt) {
        return receiptRepository.findById(idReceipt)
                .orElseThrow(() -> new IllegalArgumentException("Comprobante no encontrado con id: " + idReceipt));
    }
}
