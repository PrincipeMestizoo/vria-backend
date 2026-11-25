package com.vria.delivery.dto;

import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.users.enums.TypeRole;

import java.time.LocalDateTime;

/**
 * Movimiento de la trazabilidad de un domicilio (solo lectura).
 */
public record DeliveryStateHistoryDTO(
        Long idHistory,
        Long idDelivery,
        String nameClient,
        DeliveryTraceAction action,
        StateDelivery fromState,
        StateDelivery toState,
        String reason,
        Long actorId,
        String actorName,
        TypeRole actorRole,
        LocalDateTime changedAt
) {
}
