package com.vria.delivery.model;

import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.users.enums.TypeRole;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Registro inmutable de cada movimiento de un domicilio: qué cambió, quién y cuándo.
 * <p>
 * El domicilio y el actor se guardan como snapshot (id + datos descriptivos, sin FK), igual que las
 * notificaciones, para que la trazabilidad sobreviva a la eliminación del domicilio o del usuario.
 */
@Entity
@Immutable
@Table(name = "delivery_state_history", indexes = {
        @Index(name = "idx_delivery_history_delivery", columnList = "id_delivery, changed_at")
})
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DeliveryStateHistory {

    public static final int MAX_REASON_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_history")
    private Long idHistory;

    @Column(name = "id_delivery", nullable = false, updatable = false)
    private Long idDelivery;

    @Column(name = "name_client", nullable = false, updatable = false, length = 150)
    private String nameClient;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, updatable = false, length = 20)
    private DeliveryTraceAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_state", updatable = false, length = 20)
    private StateDelivery fromState;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_state", updatable = false, length = 20)
    private StateDelivery toState;

    @Column(name = "reason", updatable = false, length = MAX_REASON_LENGTH)
    private String reason;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private Long actorId;

    @Column(name = "actor_name", nullable = false, updatable = false, length = 201)
    private String actorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, updatable = false, length = 30)
    private TypeRole actorRole;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    /**
     * Único punto de construcción: garantiza que el registro sea coherente con su acción.
     */
    public static DeliveryStateHistory record(Delivery delivery, DeliveryTraceAction action,
                                              StateDelivery fromState, StateDelivery toState,
                                              TraceActor actor, String reason, LocalDateTime changedAt) {
        Objects.requireNonNull(delivery, "El domicilio es obligatorio");
        Objects.requireNonNull(delivery.getIdDelivery(), "El domicilio debe estar persistido");
        Objects.requireNonNull(action, "La acción es obligatoria");
        Objects.requireNonNull(actor, "El actor es obligatorio");
        Objects.requireNonNull(changedAt, "La fecha del movimiento es obligatoria");

        if (action.requiresFromState() != (fromState != null)) {
            throw new IllegalArgumentException("Estado origen inconsistente con la acción " + action);
        }
        if (action.requiresToState() != (toState != null)) {
            throw new IllegalArgumentException("Estado destino inconsistente con la acción " + action);
        }
        if (fromState != null && toState != null && DeliveryTraceAction.ofTransition(fromState, toState) != action) {
            throw new IllegalArgumentException("La transición " + fromState + " -> " + toState
                    + " no corresponde a la acción " + action);
        }
        if (reason != null && reason.length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("El motivo no puede superar " + MAX_REASON_LENGTH + " caracteres");
        }

        return DeliveryStateHistory.builder()
                .idDelivery(delivery.getIdDelivery())
                .nameClient(delivery.getNameClient())
                .action(action)
                .fromState(fromState)
                .toState(toState)
                .reason(reason)
                .actorId(actor.id())
                .actorName(actor.name())
                .actorRole(actor.role())
                .changedAt(changedAt)
                .build();
    }

    /** Snapshot del usuario que realiza el movimiento. */
    public record TraceActor(Long id, String name, TypeRole role) {
        public TraceActor {
            Objects.requireNonNull(id, "El id del actor es obligatorio");
            Objects.requireNonNull(role, "El rol del actor es obligatorio");
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("El nombre del actor es obligatorio");
            }
        }
    }
}
