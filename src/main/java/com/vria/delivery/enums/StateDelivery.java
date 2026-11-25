package com.vria.delivery.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Estados del flujo de un domicilio. El orden de declaración define la secuencia del flujo:
 * PREPARING → READY → SHIPPED → DELIVERED.
 */
@Getter
@RequiredArgsConstructor
public enum StateDelivery {
    PREPARING("En preparación"),
    READY("Lista"),
    SHIPPED("Enviada"),
    DELIVERED("Entregada");

    private final String label;

    /** Cantidad de pasos que separan este estado de {@code target} (positivo = avance). */
    public int stepsTo(StateDelivery target) {
        return target.ordinal() - this.ordinal();
    }

    public boolean isTerminal() {
        return this == DELIVERED;
    }
}
