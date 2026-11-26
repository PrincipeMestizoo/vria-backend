package com.vria.receipt.storage;

import com.vria.config.exception.ApiException;
import org.springframework.http.HttpStatus;

public class ReceiptStorageException extends ApiException {

    public ReceiptStorageException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }
}
