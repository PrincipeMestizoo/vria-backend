package com.vria.delivery.trace;

import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.model.Delivery;
import com.vria.delivery.model.DeliveryStateHistory;
import com.vria.delivery.repository.DeliveryStateHistoryRepository;
import com.vria.notifications.actor.CurrentActorProvider;
import com.vria.users.enums.TypeRole;
import com.vria.users.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryTraceRecorderTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bogota");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), ZONE);

    @Mock private DeliveryStateHistoryRepository historyRepository;
    @Mock private CurrentActorProvider actorProvider;

    private DeliveryTraceRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new DeliveryTraceRecorder(historyRepository, actorProvider, CLOCK);
    }

    private void givenActor() {
        User user = User.builder().idUser(9L).name("Luis").lastName("Gómez").role(TypeRole.ADMIN).build();
        when(actorProvider.currentActor()).thenReturn(Optional.of(user));
        when(historyRepository.save(any(DeliveryStateHistory.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Delivery delivery(StateDelivery state) {
        return Delivery.builder().idDelivery(3L).nameClient("Tienda Sol").state(state).build();
    }

    @Test
    void recordsCreationWithActorAndClockTime() {
        givenActor();

        DeliveryStateHistory entry = recorder.recordCreation(delivery(StateDelivery.PREPARING));

        assertThat(entry.getAction()).isEqualTo(DeliveryTraceAction.CREATED);
        assertThat(entry.getFromState()).isNull();
        assertThat(entry.getToState()).isEqualTo(StateDelivery.PREPARING);
        assertThat(entry.getActorId()).isEqualTo(9L);
        assertThat(entry.getActorName()).isEqualTo("Luis Gómez");
        assertThat(entry.getActorRole()).isEqualTo(TypeRole.ADMIN);
        assertThat(entry.getChangedAt()).isEqualTo(LocalDateTime.of(2026, 11, 24, 10, 0));
        verify(historyRepository).save(entry);
    }

    @Test
    void recordsAdvanceAndRevertFromPreviousState() {
        givenActor();

        assertThat(recorder.recordTransition(delivery(StateDelivery.SHIPPED), StateDelivery.READY, null).getAction())
                .isEqualTo(DeliveryTraceAction.ADVANCED);
        DeliveryStateHistory reverted =
                recorder.recordTransition(delivery(StateDelivery.READY), StateDelivery.SHIPPED, "Cliente ausente");
        assertThat(reverted.getAction()).isEqualTo(DeliveryTraceAction.REVERTED);
        assertThat(reverted.getFromState()).isEqualTo(StateDelivery.SHIPPED);
        assertThat(reverted.getToState()).isEqualTo(StateDelivery.READY);
        assertThat(reverted.getReason()).isEqualTo("Cliente ausente");
    }

    @Test
    void recordsDeletionKeepingLastState() {
        givenActor();

        DeliveryStateHistory entry = recorder.recordDeletion(delivery(StateDelivery.READY), "Pedido cancelado");

        assertThat(entry.getAction()).isEqualTo(DeliveryTraceAction.DELETED);
        assertThat(entry.getFromState()).isEqualTo(StateDelivery.READY);
        assertThat(entry.getToState()).isNull();
    }

    @Test
    void failsWithoutAuthenticatedActor() {
        when(actorProvider.currentActor()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recorder.recordCreation(delivery(StateDelivery.PREPARING)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(historyRepository);
    }

    @Test
    void rejectsTooLongReasonWithoutPersisting() {
        String reason = "x".repeat(DeliveryStateHistory.MAX_REASON_LENGTH + 1);

        assertThatThrownBy(() -> recorder.recordTransition(delivery(StateDelivery.READY), StateDelivery.PREPARING, reason))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("motivo");
        verifyNoInteractions(historyRepository);
    }

    @Test
    void normalizesReason() {
        assertThat(DeliveryTraceRecorder.normalizeReason(null)).isNull();
        assertThat(DeliveryTraceRecorder.normalizeReason("   ")).isNull();
        assertThat(DeliveryTraceRecorder.normalizeReason("  Dirección errada  ")).isEqualTo("Dirección errada");
        String max = "x".repeat(DeliveryStateHistory.MAX_REASON_LENGTH);
        assertThat(DeliveryTraceRecorder.normalizeReason("  " + max + "  ")).isEqualTo(max);
    }
}
