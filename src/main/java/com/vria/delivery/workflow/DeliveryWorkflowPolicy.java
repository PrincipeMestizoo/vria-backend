package com.vria.delivery.workflow;

import com.vria.delivery.enums.StateDelivery;

/**
 * Reglas de negocio del ciclo de vida de un domicilio.
 * Abstracción de la que dependen los servicios (DIP), de modo que la política
 * pueda reemplazarse sin modificar a sus consumidores (OCP).
 */
public interface DeliveryWorkflowPolicy {

    /** Indica si un domicilio puede pasar de {@code from} a {@code to}. */
    boolean canTransition(StateDelivery from, StateDelivery to);

    /** Indica si un domicilio puede registrarse directamente en {@code state}. */
    boolean canStartIn(StateDelivery state);

    /** Indica si un domicilio en {@code state} puede eliminarse. */
    boolean canDelete(StateDelivery state);

    /** Indica si la transición {@code from → to} exige justificar el motivo. */
    boolean transitionRequiresReason(StateDelivery from, StateDelivery to);

    /** Indica si eliminar un domicilio exige justificar el motivo. */
    boolean deletionRequiresReason();
}
