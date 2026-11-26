package com.vria.receipt.extraction;

import com.vria.config.exception.ApiException;
import lombok.Getter;

@Getter
public class ReceiptExtractionException extends ApiException {

    private final ExtractionFailure failure;

    public ReceiptExtractionException(ExtractionFailure failure) {
        super(failure.getStatus(), failure.userMessage());
        this.failure = failure;
    }
}
