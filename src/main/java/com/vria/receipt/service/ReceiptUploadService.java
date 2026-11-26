package com.vria.receipt.service;

import com.vria.config.support.Sha256;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.mapper.ReceiptMapper;
import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import com.vria.receipt.storage.ReceiptStorage;
import com.vria.receipt.storage.ReceiptStorageException;
import com.vria.receipt.validation.ReceiptFileValidator;
import com.vria.users.model.User;
import com.vria.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;

/**
 * Sube un comprobante. Es idempotente por usuario y contenido.
 * <p>
 * No es transaccional a propósito: la llamada al almacenamiento no debe retener una conexión
 * de base de datos. Cada operación del repositorio usa su propia transacción.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptUploadService {

    private final ReceiptRepository receiptRepository;
    private final UserRepository userRepository;
    private final ReceiptStorage storage;
    private final ReceiptFileValidator validator;
    private final ReceiptMapper receiptMapper;
    private final Clock clock;

    public ReceiptUploadResult upload(byte[] content, User uploader) {
        ReceiptFileType type = validator.validate(content);
        String contentHash = Sha256.hex(content);

        Optional<Receipt> existing = findExisting(uploader, contentHash);
        if (existing.isPresent()) {
            restoreIfMissing(existing.get(), content, type);
            return alreadyUploaded(existing.get());
        }

        String publicId = storage.store(content, type);
        try {
            Receipt saved = receiptRepository.saveAndFlush(receiptMapper.toEntity(publicId,
                    userRepository.getReferenceById(uploader.getIdUser()), type, contentHash,
                    content.length, clock.instant()));
            return new ReceiptUploadResult(receiptMapper.toDTO(saved), true);
        } catch (DataIntegrityViolationException ex) {
            // Otra petición con el mismo archivo ganó la carrera: se descarta esta copia
            discard(publicId);
            return alreadyUploaded(findExisting(uploader, contentHash).orElseThrow(() -> ex));
        } catch (RuntimeException ex) {
            discard(publicId);
            throw ex;
        }
    }

    // El archivo pudo borrarse del almacenamiento: sin esto nunca volvería a subirse
    private void restoreIfMissing(Receipt receipt, byte[] content, ReceiptFileType type) {
        if (storage.exists(receipt.getPublicId())) {
            return;
        }
        String publicId = storage.store(content, type);
        receipt.relocate(publicId);
        try {
            receiptRepository.saveAndFlush(receipt);
        } catch (RuntimeException ex) {
            discard(publicId);
            throw ex;
        }
    }

    private Optional<Receipt> findExisting(User uploader, String contentHash) {
        return receiptRepository.findByUploadedByIdUserAndContentHash(uploader.getIdUser(), contentHash);
    }

    private ReceiptUploadResult alreadyUploaded(Receipt receipt) {
        return new ReceiptUploadResult(receiptMapper.toDTO(receipt), false);
    }

    // Compensación: sin fila en la base de datos el archivo quedaría huérfano
    private void discard(String publicId) {
        try {
            storage.delete(publicId);
        } catch (ReceiptStorageException ex) {
            log.error("Quedó un archivo huérfano en el almacenamiento de comprobantes: {}", publicId);
        }
    }
}
