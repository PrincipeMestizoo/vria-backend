package com.vria.receipt.service;

import com.vria.receipt.dto.ReceiptDTO;

/** @param created false cuando el mismo usuario ya había subido ese archivo */
public record ReceiptUploadResult(ReceiptDTO receipt, boolean created) {
}
