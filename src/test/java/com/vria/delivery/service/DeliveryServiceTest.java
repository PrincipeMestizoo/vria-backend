package com.vria.delivery.service;

import com.vria.delivery.activity.DeliveryActivityNotifier;
import com.vria.delivery.dto.DeliveryDTO;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.exception.DeliveryWorkflowException;
import com.vria.delivery.mapper.DeliveryMapper;
import com.vria.delivery.model.Delivery;
import com.vria.delivery.repository.DeliveryRepository;
import com.vria.delivery.trace.DeliveryTraceRecorder;
import com.vria.delivery.workflow.DeliveryWorkflowValidator;
import com.vria.delivery.workflow.SequentialDeliveryWorkflowPolicy;
import com.vria.transfer.enums.PayMode;
import com.vria.users.model.User;
import com.vria.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private UserRepository userRepository;
    @Mock private DeliveryMapper deliveryMapper;
    @Mock private DeliveryActivityNotifier activityNotifier;
    @Mock private DeliveryTraceRecorder traceRecorder;

    private DeliveryService service;

    @BeforeEach
    void setUp() {
        DeliveryWorkflowValidator validator = new DeliveryWorkflowValidator(new SequentialDeliveryWorkflowPolicy());
        service = new DeliveryService(deliveryRepository, userRepository, deliveryMapper, activityNotifier,
                validator, traceRecorder);
    }

    private Delivery stored(StateDelivery state) {
        Delivery delivery = Delivery.builder().idDelivery(1L).nameClient("Cliente").state(state).build();
        when(deliveryRepository.findById(1L)).thenReturn(Optional.of(delivery));
        return delivery;
    }

    private static DeliveryDTO newDelivery(StateDelivery state) {
        return new DeliveryDTO(null, "Cliente", "Repartidor", "Calle 1", PayMode.CASH,
                LocalDateTime.of(2026, 11, 25, 10, 0), state, null, null, null);
    }

    // --- Creación -----------------------------------------------------------

    @Test
    void createRecordsInitialTrace() {
        User initiator = User.builder().idUser(4L).build();
        Delivery entity = Delivery.builder().idDelivery(1L).state(StateDelivery.PREPARING).build();
        when(userRepository.getReferenceById(4L)).thenReturn(initiator);
        when(deliveryMapper.toEntity(any(), any())).thenReturn(entity);
        when(deliveryRepository.save(entity)).thenReturn(entity);

        service.create(newDelivery(StateDelivery.PREPARING), initiator);

        InOrder order = inOrder(deliveryRepository, traceRecorder);
        order.verify(deliveryRepository).save(entity);
        order.verify(traceRecorder).recordCreation(entity);
        verify(activityNotifier).created(entity);
    }

    @Test
    void createRejectsDispatchedInitialStateWithoutTrace() {
        assertThatThrownBy(() -> service.create(newDelivery(StateDelivery.SHIPPED), User.builder().idUser(4L).build()))
                .isInstanceOf(DeliveryWorkflowException.class);

        verifyNoInteractions(deliveryRepository, traceRecorder, activityNotifier);
    }

    // --- Cambio de estado -----------------------------------------------------

    @Test
    void updatesStateAndRecordsTransitionWithReason() {
        Delivery delivery = stored(StateDelivery.READY);
        when(deliveryRepository.save(delivery)).thenReturn(delivery);

        service.updateState(1L, StateDelivery.SHIPPED, "Sale con ruta norte");

        assertThat(delivery.getState()).isEqualTo(StateDelivery.SHIPPED);
        verify(traceRecorder).recordTransition(delivery, StateDelivery.READY, "Sale con ruta norte");
        verify(activityNotifier).stateChanged(StateDelivery.READY, delivery);
    }

    @Test
    void rejectsInvalidTransitionWithoutPersistingOrTracing() {
        Delivery delivery = stored(StateDelivery.PREPARING);

        assertThatThrownBy(() -> service.updateState(1L, StateDelivery.DELIVERED, null))
                .isInstanceOf(DeliveryWorkflowException.class);

        assertThat(delivery.getState()).isEqualTo(StateDelivery.PREPARING);
        verify(deliveryRepository, never()).save(any());
        verifyNoInteractions(traceRecorder, activityNotifier);
    }

    @Test
    void sameStateIsIdempotentAndLeavesNoTrace() {
        stored(StateDelivery.SHIPPED);

        service.updateState(1L, StateDelivery.SHIPPED, null);

        verify(deliveryRepository, never()).save(any());
        verifyNoInteractions(traceRecorder, activityNotifier);
    }

    @Test
    void revertWithoutReasonIsRejectedBeforeAnyChange() {
        Delivery delivery = stored(StateDelivery.SHIPPED);

        assertThatThrownBy(() -> service.updateState(1L, StateDelivery.READY, " "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(delivery.getState()).isEqualTo(StateDelivery.SHIPPED);
        verify(deliveryRepository, never()).save(any());
        verifyNoInteractions(traceRecorder, activityNotifier);
    }

    @Test
    void revertWithReasonIsTraced() {
        Delivery delivery = stored(StateDelivery.SHIPPED);
        when(deliveryRepository.save(delivery)).thenReturn(delivery);

        service.updateState(1L, StateDelivery.READY, "Cliente ausente");

        verify(traceRecorder).recordTransition(delivery, StateDelivery.SHIPPED, "Cliente ausente");
    }

    @Test
    void propagatesTraceFailureSoTransactionRollsBack() {
        Delivery delivery = stored(StateDelivery.READY);
        when(deliveryRepository.save(delivery)).thenReturn(delivery);
        when(traceRecorder.recordTransition(any(), any(), any())).thenThrow(new IllegalStateException("sin actor"));

        assertThatThrownBy(() -> service.updateState(1L, StateDelivery.SHIPPED, null))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(activityNotifier);
    }

    // --- Eliminación ----------------------------------------------------------

    @Test
    void deleteRecordsTraceBeforeRemoving() {
        Delivery delivery = stored(StateDelivery.READY);

        service.delete(1L, "Cliente canceló");

        InOrder order = inOrder(traceRecorder, deliveryRepository);
        order.verify(traceRecorder).recordDeletion(delivery, "Cliente canceló");
        order.verify(deliveryRepository).delete(delivery);
        verify(activityNotifier).deleted(delivery);
    }

    @Test
    void deleteWithoutReasonIsRejected() {
        stored(StateDelivery.PREPARING);

        assertThatThrownBy(() -> service.delete(1L, null)).isInstanceOf(IllegalArgumentException.class);

        verify(deliveryRepository, never()).delete(any());
        verifyNoInteractions(traceRecorder, activityNotifier);
    }

    @Test
    void rejectsDeletingDispatchedDeliveryWithoutTrace() {
        stored(StateDelivery.SHIPPED);

        assertThatThrownBy(() -> service.delete(1L, "motivo")).isInstanceOf(DeliveryWorkflowException.class);

        verify(deliveryRepository, never()).delete(any());
        verifyNoInteractions(traceRecorder, activityNotifier);
    }
}
