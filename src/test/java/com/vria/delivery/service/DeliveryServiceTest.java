package com.vria.delivery.service;

import com.vria.delivery.activity.DeliveryActivityNotifier;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.exception.DeliveryWorkflowException;
import com.vria.delivery.mapper.DeliveryMapper;
import com.vria.delivery.model.Delivery;
import com.vria.delivery.repository.DeliveryRepository;
import com.vria.delivery.workflow.DeliveryWorkflowValidator;
import com.vria.delivery.workflow.SequentialDeliveryWorkflowPolicy;
import com.vria.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    private DeliveryService service;

    @BeforeEach
    void setUp() {
        DeliveryWorkflowValidator validator = new DeliveryWorkflowValidator(new SequentialDeliveryWorkflowPolicy());
        service = new DeliveryService(deliveryRepository, userRepository, deliveryMapper, activityNotifier, validator);
    }

    private Delivery stored(StateDelivery state) {
        Delivery delivery = Delivery.builder().idDelivery(1L).nameClient("Cliente").state(state).build();
        when(deliveryRepository.findById(1L)).thenReturn(Optional.of(delivery));
        return delivery;
    }

    @Test
    void updatesStateAndNotifiesOnValidTransition() {
        Delivery delivery = stored(StateDelivery.READY);
        when(deliveryRepository.save(delivery)).thenReturn(delivery);

        service.updateState(1L, StateDelivery.SHIPPED);

        assertThat(delivery.getState()).isEqualTo(StateDelivery.SHIPPED);
        verify(activityNotifier).stateChanged(StateDelivery.READY, delivery);
    }

    @Test
    void rejectsInvalidTransitionWithoutPersisting() {
        Delivery delivery = stored(StateDelivery.PREPARING);

        assertThatThrownBy(() -> service.updateState(1L, StateDelivery.DELIVERED))
                .isInstanceOf(DeliveryWorkflowException.class);

        assertThat(delivery.getState()).isEqualTo(StateDelivery.PREPARING);
        verify(deliveryRepository, never()).save(any());
        verifyNoInteractions(activityNotifier);
    }

    @Test
    void sameStateIsIdempotent() {
        stored(StateDelivery.SHIPPED);

        service.updateState(1L, StateDelivery.SHIPPED);

        verify(deliveryRepository, never()).save(any());
        verifyNoInteractions(activityNotifier);
    }

    @Test
    void rejectsDeletingDispatchedDelivery() {
        stored(StateDelivery.SHIPPED);

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(DeliveryWorkflowException.class);

        verify(deliveryRepository, never()).delete(any());
        verifyNoInteractions(activityNotifier);
    }
}
