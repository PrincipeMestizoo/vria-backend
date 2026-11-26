package com.vria.transfer.validation;

import com.vria.transfer.model.Transfer;

/** Transferencia aún no guardada, con su comprobante (si lo tiene) ya verificado como propio. */
public record TransferCandidate(Transfer transfer) {
}
