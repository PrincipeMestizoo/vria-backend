package com.vria.transfer.validation;

import com.vria.config.exception.ApiException;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.model.Receipt;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class ReceiptAvailableRule implements TransferRegistrationRule {

    @Override
    public void check(TransferCandidate candidate) {
        Receipt receipt = candidate.transfer().getReceipt();
        if (receipt != null && !receipt.getStatus().canTransitionTo(ReceiptStatus.USADO)) {
            throw new ApiException(HttpStatus.CONFLICT, "El comprobante ya se usó en otra transferencia");
        }
    }
}
