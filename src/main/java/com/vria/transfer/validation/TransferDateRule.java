package com.vria.transfer.validation;

import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
@Order(2)
@RequiredArgsConstructor
public class TransferDateRule implements TransferRegistrationRule {

    // La fecha llega sin zona horaria: el margen evita rechazos si el servidor está en otra zona
    private static final int TOLERANCE_DAYS = 1;

    private final Clock clock;

    @Override
    public void check(TransferCandidate candidate) {
        if (candidate.transfer().getDateTransfer().isAfter(LocalDateTime.now(clock).plusDays(TOLERANCE_DAYS))) {
            throw new IllegalArgumentException("La fecha de la transferencia no puede estar en el futuro");
        }
    }
}
