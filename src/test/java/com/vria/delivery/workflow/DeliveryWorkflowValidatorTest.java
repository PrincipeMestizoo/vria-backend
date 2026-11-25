package com.vria.delivery.workflow;

import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.exception.DeliveryWorkflowException;
import com.vria.delivery.model.Delivery;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryWorkflowValidatorTest {

    private final DeliveryWorkflowValidator validator =
            new DeliveryWorkflowValidator(new SequentialDeliveryWorkflowPolicy());

    private static Delivery inState(StateDelivery state) {
        return Delivery.builder().idDelivery(1L).nameClient("Cliente").state(state).build();
    }

    @Test
    void acceptsValidTransition() {
        assertThatCode(() -> validator.validateTransition(inState(StateDelivery.PREPARING), StateDelivery.READY, null))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsSkippingSteps() {
        assertThatThrownBy(() -> validator.validateTransition(inState(StateDelivery.PREPARING), StateDelivery.DELIVERED, null))
                .isInstanceOf(DeliveryWorkflowException.class)
                .hasMessageContaining("un paso a la vez");
    }

    @Test
    void rejectsChangesOnDeliveredDeliveries() {
        assertThatThrownBy(() -> validator.validateTransition(inState(StateDelivery.DELIVERED), StateDelivery.SHIPPED, "motivo"))
                .isInstanceOf(DeliveryWorkflowException.class)
                .hasMessageContaining("confirmadas");
    }

    @Test
    void rejectsCreationAfterDispatch() {
        assertThatThrownBy(() -> validator.validateCreation(StateDelivery.SHIPPED))
                .isInstanceOf(DeliveryWorkflowException.class);
        assertThatCode(() -> validator.validateCreation(StateDelivery.READY)).doesNotThrowAnyException();
    }

    @Test
    void rejectsDeletionOfDispatchedDeliveries() {
        assertThatThrownBy(() -> validator.validateDeletion(inState(StateDelivery.SHIPPED), "motivo"))
                .isInstanceOf(DeliveryWorkflowException.class);
        assertThatCode(() -> validator.validateDeletion(inState(StateDelivery.PREPARING), "Cancelado"))
                .doesNotThrowAnyException();
    }

    @Test
    void revertRequiresReason() {
        assertThatThrownBy(() -> validator.validateTransition(inState(StateDelivery.SHIPPED), StateDelivery.READY, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("motivo");
        assertThatThrownBy(() -> validator.validateTransition(inState(StateDelivery.SHIPPED), StateDelivery.READY, "   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatCode(() -> validator.validateTransition(inState(StateDelivery.SHIPPED), StateDelivery.READY, "Cliente ausente"))
                .doesNotThrowAnyException();
    }

    @Test
    void advanceDoesNotRequireReason() {
        assertThatCode(() -> validator.validateTransition(inState(StateDelivery.READY), StateDelivery.SHIPPED, null))
                .doesNotThrowAnyException();
    }

    @Test
    void deletionRequiresReason() {
        assertThatThrownBy(() -> validator.validateDeletion(inState(StateDelivery.READY), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("motivo");
        assertThatThrownBy(() -> validator.validateDeletion(inState(StateDelivery.READY), ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void invalidTransitionIsReportedBeforeMissingReason() {
        // Saltar etapas es un conflicto de flujo (409), aunque además falte el motivo.
        assertThatThrownBy(() -> validator.validateTransition(inState(StateDelivery.DELIVERED), StateDelivery.READY, null))
                .isInstanceOf(DeliveryWorkflowException.class);
    }
}
