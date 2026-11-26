package com.vria.transfer.support;

import com.vria.config.support.Sha256;
import com.vria.transfer.dto.TransferDTO;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Huella de los datos que el cliente puede definir al registrar. Ignora diferencias de forma
 * que no cambian lo que se guarda (espacios sobrantes, ceros decimales, moneda por defecto).
 */
public final class RequestFingerprint {

    private RequestFingerprint() {
    }

    public static String of(TransferDTO dto) {
        String canonical = Stream.of(
                        dto.amount().stripTrailingZeros().toPlainString(),
                        dto.currencyOrDefault(),
                        dto.destination().strip(),
                        dto.dateTransfer().toString(),
                        dto.nameClient().strip(),
                        dto.bank().strip(),
                        dto.reference().strip(),
                        String.valueOf(dto.receiptId()))
                // Con el largo delante, dos combinaciones distintas no producen el mismo texto
                .map(value -> value.length() + ":" + value)
                .collect(Collectors.joining("|"));
        return Sha256.hex(canonical.getBytes(StandardCharsets.UTF_8));
    }
}
