package com.vria.delivery.enums;

/**
 * Tipo de movimiento registrado en la trazabilidad de un domicilio.
 */
public enum DeliveryTraceAction {
    /** Registro inicial del domicilio (sin estado previo). */
    CREATED,
    /** Avance de un paso en el flujo. */
    ADVANCED,
    /** Retroceso de un paso como corrección. */
    REVERTED,
    /** Eliminación del domicilio (sin estado destino). */
    DELETED;

    /** Clasifica una transición entre dos estados existentes. */
    public static DeliveryTraceAction ofTransition(StateDelivery from, StateDelivery to) {
        if (from == null || to == null || from == to) {
            throw new IllegalArgumentException("Una transición requiere un estado origen y un estado destino distintos");
        }
        return from.stepsTo(to) > 0 ? ADVANCED : REVERTED;
    }

    public boolean requiresFromState() {
        return this != CREATED;
    }

    public boolean requiresToState() {
        return this != DELETED;
    }
}
