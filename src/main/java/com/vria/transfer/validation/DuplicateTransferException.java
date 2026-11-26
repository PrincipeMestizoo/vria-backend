package com.vria.transfer.validation;

import com.vria.config.exception.ApiException;
import org.springframework.http.HttpStatus;

public class DuplicateTransferException extends ApiException {

    public DuplicateTransferException() {
        super(HttpStatus.CONFLICT, "Ya existe una transferencia con la misma referencia, banco y monto");
    }
}
