package com.vria.delivery.workflow;

import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.exception.DeliveryWorkflowException;
import com.vria.delivery.model.Delivery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Aplica la {@link DeliveryWorkflowPolicy} sobre operaciones concretas y redacta el motivo del rechazo.
 * Separa "qué está permitido" (política) de "cómo se informa" (validador) — SRP.
 */
@Component
@RequiredArgsConstructor
public class DeliveryWorkflowValidator {

    private final DeliveryWorkflowPolicy policy;

    public void validateCreation(StateDelivery initialState) {
        if (!policy.canStartIn(initialState)) {
            throw new DeliveryWorkflowException("Un domicilio nuevo solo puede registrarse en preparación o listo para despacho.");
        }
    }

    public void validateTransition(Delivery delivery, StateDelivery target, String reason) {
        StateDelivery current = delivery.getState();
        if (!policy.canTransition(current, target)) {
            if (current.isTerminal()) {
                throw new DeliveryWorkflowException("Las entregas confirmadas no pueden cambiar de estado.");
            }
            throw new DeliveryWorkflowException("No se puede pasar de \"" + current.getLabel() + "\" a \""
                    + target.getLabel() + "\": el domicilio debe avanzar un paso a la vez.");
        }
        if (policy.transitionRequiresReason(current, target) && isBlank(reason)) {
            throw new IllegalArgumentException("Debes indicar el motivo para retroceder el domicilio a \""
                    + target.getLabel() + "\".");
        }
    }

    public void validateDeletion(Delivery delivery, String reason) {
        if (!policy.canDelete(delivery.getState())) {
            throw new DeliveryWorkflowException("Solo se pueden eliminar domicilios que aún no han sido despachados.");
        }
        if (policy.deletionRequiresReason() && isBlank(reason)) {
            throw new IllegalArgumentException("Debes indicar el motivo para eliminar el domicilio.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
