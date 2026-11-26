package com.vria.receipt.service;

import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import com.vria.receipt.storage.ReceiptStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Nombra el archivo como referencia_fecha_id. Se hace al registrar la transferencia porque al subirlo
 * aún no se conocen esos datos. Es de mejor esfuerzo: si falla, el comprobante conserva su nombre.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptNamingService {

    private static final int MAX_REFERENCE_LENGTH = 60;

    private final ReceiptRepository receiptRepository;
    private final ReceiptStorage storage;

    public void nameAfterTransfer(UUID idReceipt, String reference, LocalDate date) {
        try {
            Receipt receipt = receiptRepository.findById(idReceipt).orElseThrow();
            rename(receipt, fileName(idReceipt, reference, date));
        } catch (RuntimeException ex) {
            log.warn("El comprobante {} conserva su nombre anterior ({})", idReceipt, ex.getClass().getSimpleName());
        }
    }

    private void rename(Receipt receipt, String name) {
        String previous = receipt.getPublicId();
        String renamed = storage.rename(previous, name);
        receipt.relocate(renamed);
        try {
            receiptRepository.saveAndFlush(receipt);
        } catch (RuntimeException ex) {
            // La base de datos conserva el identificador anterior: el archivo debe volver a él
            storage.rename(renamed, baseName(previous));
            throw ex;
        }
    }

    // El sufijo evita choques entre comprobantes con la misma referencia y fecha
    static String fileName(UUID idReceipt, String reference, LocalDate date) {
        String slug = Normalizer.normalize(reference, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (slug.length() > MAX_REFERENCE_LENGTH) {
            slug = slug.substring(0, MAX_REFERENCE_LENGTH);
        }
        return (slug.isEmpty() ? "comprobante" : slug) + "_" + date + "_" + idReceipt.toString().substring(0, 8);
    }

    private static String baseName(String publicId) {
        return publicId.substring(publicId.lastIndexOf('/') + 1, publicId.lastIndexOf('.'));
    }
}
