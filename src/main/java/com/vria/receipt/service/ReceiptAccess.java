package com.vria.receipt.service;

import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Única regla de acceso a un comprobante: solo quien lo subió puede usarlo, sin excepción por rol.
 * Debe llamarse dentro de una transacción.
 */
@Component
@RequiredArgsConstructor
public class ReceiptAccess {

    private final ReceiptRepository receiptRepository;

    public Receipt findOwned(UUID idReceipt, Long idUser) {
        Receipt receipt = receiptRepository.findById(idReceipt)
                .orElseThrow(() -> new IllegalArgumentException("Comprobante no encontrado con id: " + idReceipt));
        if (!receipt.isOwnedBy(idUser)) {
            throw new AccessDeniedException("El comprobante pertenece a otro usuario");
        }
        return receipt;
    }
}
