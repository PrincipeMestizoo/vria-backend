package com.vria.transfer.mapper;

import com.vria.receipt.model.Receipt;
import com.vria.transfer.dto.TransferDTO;
import com.vria.transfer.enums.TransferOrigin;
import com.vria.transfer.enums.TransferStatus;
import com.vria.transfer.model.Transfer;
import com.vria.transfer.support.DuplicateKey;
import com.vria.users.model.User;
import org.springframework.stereotype.Component;

import java.math.RoundingMode;
import java.time.Instant;

/**
 * Conversiones entre la entidad Transfer y su DTO.
 */
@Component
public class TransferMapper {

    public TransferDTO toDTO(Transfer transfer) {
        User user = transfer.getRegisteredBy();
        Receipt receipt = transfer.getReceipt();
        return new TransferDTO(
                transfer.getIdTransfer(),
                transfer.getAmount(),
                transfer.getDestination(),
                transfer.getDateTransfer(),
                transfer.getNameClient(),
                transfer.getBank(),
                transfer.getReference(),
                transfer.getCurrency(),
                receipt == null ? null : receipt.getIdReceipt(),
                transfer.getStatus(),
                transfer.getOrigin(),
                transfer.getCreatedAt(),
                user == null ? null : user.getIdUser(),
                user == null ? null : user.fullName()
        );
    }

    /** El estado y el origen los fija el servidor: lo que envíe el cliente se ignora. */
    public Transfer toEntity(TransferDTO dto, User registeredBy, Receipt receipt, Instant createdAt) {
        String reference = dto.reference().strip();
        String bank = dto.bank().strip();
        return Transfer.builder()
                // La validación ya garantiza máximo 2 decimales
                .amount(dto.amount().setScale(2, RoundingMode.UNNECESSARY))
                .currency(dto.currencyOrDefault())
                .destination(dto.destination().strip())
                .dateTransfer(dto.dateTransfer())
                .nameClient(dto.nameClient().strip())
                .bank(bank)
                .reference(reference)
                .referenceKey(DuplicateKey.of(reference))
                .bankKey(DuplicateKey.of(bank))
                .status(TransferStatus.PENDIENTE_CONCILIACION)
                .origin(TransferOrigin.WEB)
                .receipt(receipt)
                .registeredBy(registeredBy)
                .createdAt(createdAt)
                .build();
    }
}
