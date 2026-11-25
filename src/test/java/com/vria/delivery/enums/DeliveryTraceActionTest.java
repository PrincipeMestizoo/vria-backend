package com.vria.delivery.enums;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryTraceActionTest {

    @ParameterizedTest(name = "{0} -> {1} = {2}")
    @CsvSource({
            "PREPARING, READY, ADVANCED",
            "SHIPPED, DELIVERED, ADVANCED",
            "READY, PREPARING, REVERTED",
            "SHIPPED, READY, REVERTED",
    })
    void classifiesTransitions(StateDelivery from, StateDelivery to, DeliveryTraceAction expected) {
        assertThat(DeliveryTraceAction.ofTransition(from, to)).isEqualTo(expected);
    }

    @Test
    void rejectsSameOrMissingStates() {
        assertThatThrownBy(() -> DeliveryTraceAction.ofTransition(StateDelivery.READY, StateDelivery.READY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DeliveryTraceAction.ofTransition(null, StateDelivery.READY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DeliveryTraceAction.ofTransition(StateDelivery.READY, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void declaresRequiredStatesPerAction() {
        assertThat(DeliveryTraceAction.CREATED.requiresFromState()).isFalse();
        assertThat(DeliveryTraceAction.CREATED.requiresToState()).isTrue();
        assertThat(DeliveryTraceAction.DELETED.requiresFromState()).isTrue();
        assertThat(DeliveryTraceAction.DELETED.requiresToState()).isFalse();
        assertThat(DeliveryTraceAction.ADVANCED.requiresFromState()).isTrue();
        assertThat(DeliveryTraceAction.REVERTED.requiresToState()).isTrue();
    }
}
