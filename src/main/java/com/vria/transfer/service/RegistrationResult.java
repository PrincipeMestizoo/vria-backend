package com.vria.transfer.service;

import com.vria.transfer.dto.TransferDTO;

/** @param created false cuando es la repetición de una petición ya atendida */
public record RegistrationResult(
        TransferDTO transfer,
        boolean created) {
}
