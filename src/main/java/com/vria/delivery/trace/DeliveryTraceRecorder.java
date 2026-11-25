package com.vria.delivery.trace;

import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.model.Delivery;
import com.vria.delivery.model.DeliveryStateHistory;
import com.vria.delivery.model.DeliveryStateHistory.TraceActor;
import com.vria.delivery.repository.DeliveryStateHistoryRepository;
import com.vria.notifications.actor.CurrentActorProvider;
import com.vria.users.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Registra en la trazabilidad cada movimiento de un domicilio con su actor y fecha.
 * Se ejecuta dentro de la transacción del servicio: si el registro falla, el cambio no se aplica.
 */
@Component
@RequiredArgsConstructor
public class DeliveryTraceRecorder {

    private final DeliveryStateHistoryRepository historyRepository;
    private final CurrentActorProvider actorProvider;
    private final Clock clock;

    public DeliveryStateHistory recordCreation(Delivery delivery) {
        return save(delivery, DeliveryTraceAction.CREATED, null, delivery.getState(), null);
    }

    public DeliveryStateHistory recordTransition(Delivery delivery, StateDelivery previous, String reason) {
        DeliveryTraceAction action = DeliveryTraceAction.ofTransition(previous, delivery.getState());
        return save(delivery, action, previous, delivery.getState(), reason);
    }

    public DeliveryStateHistory recordDeletion(Delivery delivery, String reason) {
        return save(delivery, DeliveryTraceAction.DELETED, delivery.getState(), null, reason);
    }

    private DeliveryStateHistory save(Delivery delivery, DeliveryTraceAction action,
                                      StateDelivery from, StateDelivery to, String reason) {
        // Primero la entrada del cliente (400) y luego el contexto de seguridad.
        String normalizedReason = normalizeReason(reason);
        DeliveryStateHistory entry = DeliveryStateHistory.record(
                delivery, action, from, to, currentActor(), normalizedReason, LocalDateTime.now(clock));
        return historyRepository.save(entry);
    }

    private TraceActor currentActor() {
        User user = actorProvider.currentActor()
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo identificar al usuario que realiza el movimiento del domicilio"));
        return new TraceActor(user.getIdUser(), user.fullName(), user.getRole());
    }

    /** Motivo opcional: se recortan espacios, vacío equivale a sin motivo y se valida la longitud. */
    static String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return null;
        }
        String trimmed = reason.strip();
        if (trimmed.length() > DeliveryStateHistory.MAX_REASON_LENGTH) {
            throw new IllegalArgumentException(
                    "El motivo no puede superar " + DeliveryStateHistory.MAX_REASON_LENGTH + " caracteres");
        }
        return trimmed;
    }
}
