package com.vria.transfer.service;

import com.vria.receipt.model.Receipt;
import com.vria.receipt.service.ReceiptAccess;
import com.vria.transfer.activity.TransferActivityNotifier;
import com.vria.transfer.dto.TransferDTO;
import com.vria.transfer.enums.TransferStatus;
import com.vria.transfer.mapper.TransferMapper;
import com.vria.transfer.model.Transfer;
import com.vria.transfer.repository.TransferRepository;
import com.vria.transfer.validation.TransferCandidate;
import com.vria.transfer.validation.TransferRegistrationRule;
import com.vria.users.model.User;
import com.vria.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class TransferService {

    private final TransferRepository transferRepository;
    private final UserRepository userRepository;
    private final ReceiptAccess receiptAccess;
    private final TransferMapper transferMapper;
    private final TransferActivityNotifier activityNotifier;
    /** Cadena de validación, en el orden que declara cada regla. */
    private final List<TransferRegistrationRule> registrationRules;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<TransferDTO> findAll() {
        return transferRepository.findAll().stream().map(transferMapper::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public TransferDTO findById(Long id) {
        return transferMapper.toDTO(findEntity(id));
    }

    @Transactional(readOnly = true)
    public Optional<StoredRegistration> findRegistration(Long idUser, String idempotencyKey) {
        return transferRepository.findByRegisteredByIdUserAndIdempotencyKey(idUser, idempotencyKey)
                .map(transfer -> new StoredRegistration(transfer.getRequestHash(), transferMapper.toDTO(transfer)));
    }

    /**
     * Crea la transferencia y marca su comprobante como usado, en una sola transacción.
     * La idempotencia la resuelve {@link TransferRegistrationService}.
     */
    public TransferDTO create(TransferDTO dto, String idempotencyKey, String requestHash, User actor) {
        Receipt receipt = dto.receiptId() == null ? null
                : receiptAccess.findOwned(dto.receiptId(), actor.getIdUser());
        Transfer transfer = transferMapper.toEntity(dto,
                userRepository.getReferenceById(actor.getIdUser()), receipt, clock.instant());
        transfer.setIdempotencyKey(idempotencyKey);
        transfer.setRequestHash(requestHash);

        TransferCandidate candidate = new TransferCandidate(transfer);
        registrationRules.forEach(rule -> rule.check(candidate));

        Transfer saved = transferRepository.save(transfer);
        if (receipt != null) {
            receipt.markUsed();
        }
        activityNotifier.created(saved);
        return transferMapper.toDTO(saved);
    }

    public TransferDTO updateStatus(Long id, TransferStatus status) {
        Transfer transfer = findEntity(id);
        // Repetir el mismo estado no es un cambio: no se notifica
        if (transfer.getStatus() != status) {
            transfer.setStatus(status);
            activityNotifier.statusChanged(transfer);
        }
        return transferMapper.toDTO(transfer);
    }

    public void delete(Long id) {
        Transfer transfer = findEntity(id);
        if (transfer.getReceipt() != null) {
            transfer.getReceipt().release();
        }
        transferRepository.delete(transfer);
        activityNotifier.deleted(transfer);
    }

    private Transfer findEntity(Long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Transferencia no encontrada con id: " + id));
    }
}
