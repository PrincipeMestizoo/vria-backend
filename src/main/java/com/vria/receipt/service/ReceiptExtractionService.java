package com.vria.receipt.service;

import com.vria.config.exception.ApiException;
import com.vria.receipt.dto.ReceiptDraftDTO;
import com.vria.receipt.extraction.ReceiptExtractor;
import com.vria.receipt.model.ExtractedData;
import com.vria.receipt.storage.ReceiptStorage;
import com.vria.users.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Orquesta la lectura de un comprobante: reserva, descarga, lectura por IA y guardado del borrador.
 * Nunca crea transferencias. Si algo falla, el comprobante sigue en SUBIDO y puede reintentarse
 * o registrarse a mano.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptExtractionService {

    private final ReceiptExtractionStore store;
    private final ReceiptStorage storage;
    private final ReceiptExtractor extractor;

    public ReceiptDraftDTO extract(UUID idReceipt, User user) {
        ExtractionTicket ticket = claim(idReceipt, user);
        if (ticket.hasDraft()) {
            return ticket.draft();
        }
        ExtractedData data;
        try {
            data = extractor.extract(storage.fetch(ticket.publicId()), ticket.fileType());
        } catch (RuntimeException ex) {
            release(idReceipt, ex);
            throw ex;
        }
        try {
            return store.complete(idReceipt, data);
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "El comprobante cambió mientras se leía");
        }
    }

    private ExtractionTicket claim(UUID idReceipt, User user) {
        try {
            return store.claim(idReceipt, user.getIdUser());
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya hay una lectura en curso para este comprobante");
        }
    }

    // Si no se puede liberar, la reserva caduca sola; el error original es el que importa
    private void release(UUID idReceipt, RuntimeException cause) {
        HttpStatus status = cause instanceof ApiException api ? api.getStatus() : HttpStatus.INTERNAL_SERVER_ERROR;
        try {
            store.fail(idReceipt, status);
        } catch (RuntimeException ex) {
            log.warn("No se pudo liberar la lectura del comprobante {} ({})", idReceipt, ex.getClass().getSimpleName());
        }
    }
}
