package com.vria.transfer.dto;

import com.vria.transfer.enums.TransferStatus;
import jakarta.validation.constraints.NotNull;

public record TransferStatusDTO(
        @NotNull(message = "El estado es obligatorio")
        TransferStatus status
) {
}
