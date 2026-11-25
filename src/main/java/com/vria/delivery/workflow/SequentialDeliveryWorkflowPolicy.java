package com.vria.delivery.workflow;

import com.vria.delivery.enums.StateDelivery;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

/**
 * Flujo secuencial de domicilios (espejo de {@code delivery-workflow.ts} en el frontend):
 * <ul>
 *     <li>Se avanza un solo paso a la vez; no se pueden saltar etapas.</li>
 *     <li>Se permite retroceder un paso como corrección, excepto desde un estado terminal.</li>
 *     <li>Un domicilio nuevo solo puede iniciar antes de salir de bodega (PREPARING / READY).</li>
 *     <li>Solo se eliminan domicilios que aún no han sido despachados (PREPARING / READY).</li>
 *     <li>Retroceder o eliminar exige un motivo, para que la corrección quede justificada en la trazabilidad.</li>
 * </ul>
 */
@Component
public class SequentialDeliveryWorkflowPolicy implements DeliveryWorkflowPolicy {

    private static final Set<StateDelivery> INITIAL_STATES = EnumSet.of(StateDelivery.PREPARING, StateDelivery.READY);
    private static final Set<StateDelivery> DELETABLE_STATES = EnumSet.of(StateDelivery.PREPARING, StateDelivery.READY);

    @Override
    public boolean canTransition(StateDelivery from, StateDelivery to) {
        if (from == null || to == null || from.isTerminal()) {
            return false;
        }
        return Math.abs(from.stepsTo(to)) == 1;
    }

    @Override
    public boolean canStartIn(StateDelivery state) {
        return state != null && INITIAL_STATES.contains(state);
    }

    @Override
    public boolean canDelete(StateDelivery state) {
        return state != null && DELETABLE_STATES.contains(state);
    }

    @Override
    public boolean transitionRequiresReason(StateDelivery from, StateDelivery to) {
        return from != null && to != null && from.stepsTo(to) < 0;
    }

    @Override
    public boolean deletionRequiresReason() {
        return true;
    }
}
