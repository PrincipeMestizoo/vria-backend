package com.vria.transfer.validation;

import com.vria.transfer.model.Transfer;
import com.vria.transfer.repository.TransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Una transferencia es la misma si coinciden referencia, banco y monto. */
@Component
@Order(3)
@RequiredArgsConstructor
public class DuplicateTransferRule implements TransferRegistrationRule {

    private final TransferRepository transferRepository;

    @Override
    public void check(TransferCandidate candidate) {
        Transfer transfer = candidate.transfer();
        if (transfer.getReferenceKey().isEmpty() || transfer.getBankKey().isEmpty()) {
            throw new IllegalArgumentException("La referencia y el banco deben tener caracteres válidos");
        }
        if (transferRepository.existsByReferenceKeyAndBankKeyAndAmount(
                transfer.getReferenceKey(), transfer.getBankKey(), transfer.getAmount())) {
            throw new DuplicateTransferException();
        }
    }
}
