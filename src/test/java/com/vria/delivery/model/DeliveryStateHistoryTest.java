package com.vria.delivery.model;

import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.model.DeliveryStateHistory.TraceActor;
import com.vria.users.enums.TypeRole;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static com.vria.delivery.enums.DeliveryTraceAction.*;
import static com.vria.delivery.enums.StateDelivery.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryStateHistoryTest {

    private static final TraceActor ACTOR = new TraceActor(7L, "Ana Pérez", TypeRole.COMMERCIAL_ADVISOR);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 10, 30);

    private static Delivery delivery() {
        return Delivery.builder().idDelivery(1L).nameClient("Cliente").state(READY).build();
    }

    private static DeliveryStateHistory record(DeliveryTraceAction action, StateDelivery from, StateDelivery to) {
        return DeliveryStateHistory.record(delivery(), action, from, to, ACTOR, null, NOW);
    }

    @Test
    void buildsSnapshotOfDeliveryAndActor() {
        DeliveryStateHistory entry =
                DeliveryStateHistory.record(delivery(), ADVANCED, PREPARING, READY, ACTOR, "Pedido completo", NOW);

        assertThat(entry.getIdDelivery()).isEqualTo(1L);
        assertThat(entry.getNameClient()).isEqualTo("Cliente");
        assertThat(entry.getAction()).isEqualTo(ADVANCED);
        assertThat(entry.getFromState()).isEqualTo(PREPARING);
        assertThat(entry.getToState()).isEqualTo(READY);
        assertThat(entry.getActorId()).isEqualTo(7L);
        assertThat(entry.getActorName()).isEqualTo("Ana Pérez");
        assertThat(entry.getActorRole()).isEqualTo(TypeRole.COMMERCIAL_ADVISOR);
        assertThat(entry.getReason()).isEqualTo("Pedido completo");
        assertThat(entry.getChangedAt()).isEqualTo(NOW);
    }

    @Test
    void acceptsConsistentActions() {
        assertThat(record(CREATED, null, PREPARING).getAction()).isEqualTo(CREATED);
        assertThat(record(REVERTED, SHIPPED, READY).getAction()).isEqualTo(REVERTED);
        assertThat(record(DELETED, READY, null).getToState()).isNull();
    }

    @Test
    void creationMustNotHaveFromState() {
        assertThatThrownBy(() -> record(CREATED, PREPARING, READY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("origen");
    }

    @Test
    void deletionMustNotHaveToState() {
        assertThatThrownBy(() -> record(DELETED, READY, PREPARING))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("destino");
    }

    @Test
    void transitionMustHaveBothStates() {
        assertThatThrownBy(() -> record(ADVANCED, null, READY)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> record(ADVANCED, READY, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void actionMustMatchTransitionDirection() {
        assertThatThrownBy(() -> record(ADVANCED, READY, PREPARING))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no corresponde");
        assertThatThrownBy(() -> record(REVERTED, PREPARING, READY))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsReasonOverMaxLength() {
        String longReason = "x".repeat(DeliveryStateHistory.MAX_REASON_LENGTH + 1);
        assertThatThrownBy(() -> DeliveryStateHistory.record(delivery(), ADVANCED, PREPARING, READY, ACTOR, longReason, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requiresPersistedDeliveryActorAndTimestamp() {
        Delivery unsaved = Delivery.builder().nameClient("Cliente").state(READY).build();
        assertThatThrownBy(() -> DeliveryStateHistory.record(unsaved, CREATED, null, READY, ACTOR, null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> DeliveryStateHistory.record(delivery(), CREATED, null, READY, null, null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> DeliveryStateHistory.record(delivery(), CREATED, null, READY, ACTOR, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void actorRequiresIdNameAndRole() {
        assertThatThrownBy(() -> new TraceActor(null, "Ana", TypeRole.ADMIN)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TraceActor(1L, " ", TypeRole.ADMIN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TraceActor(1L, "Ana", null)).isInstanceOf(NullPointerException.class);
    }
}
