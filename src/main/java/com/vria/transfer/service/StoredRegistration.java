package com.vria.transfer.service;

import com.vria.transfer.dto.TransferDTO;

/** Transferencia ya guardada con una Idempotency-Key. */
public record StoredRegistration(String requestHash, TransferDTO transfer) {
}
