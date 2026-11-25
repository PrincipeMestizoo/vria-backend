package com.vria.delivery.workflow;

import com.vria.delivery.enums.StateDelivery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class SequentialDeliveryWorkflowPolicyTest {

    private final DeliveryWorkflowPolicy policy = new SequentialDeliveryWorkflowPolicy();

    @ParameterizedTest(name = "{0} -> {1} = {2}")
    @CsvSource({
            // Avance de un paso
            "PREPARING, READY, true",
            "READY, SHIPPED, true",
            "SHIPPED, DELIVERED, true",
            // Retroceso de un paso (corrección)
            "READY, PREPARING, true",
            "SHIPPED, READY, true",
            // Saltos de etapa
            "PREPARING, SHIPPED, false",
            "PREPARING, DELIVERED, false",
            "READY, DELIVERED, false",
            "SHIPPED, PREPARING, false",
            // Estado terminal
            "DELIVERED, SHIPPED, false",
            "DELIVERED, PREPARING, false",
            // Mismo estado
            "READY, READY, false",
    })
    void canTransition(StateDelivery from, StateDelivery to, boolean expected) {
        assertThat(policy.canTransition(from, to)).isEqualTo(expected);
    }

    @Test
    void rejectsNullStates() {
        assertThat(policy.canTransition(null, StateDelivery.READY)).isFalse();
        assertThat(policy.canTransition(StateDelivery.READY, null)).isFalse();
        assertThat(policy.canStartIn(null)).isFalse();
        assertThat(policy.canDelete(null)).isFalse();
    }

    @ParameterizedTest(name = "{0} -> {1} requiere motivo = {2}")
    @CsvSource({
            "READY, PREPARING, true",
            "SHIPPED, READY, true",
            "PREPARING, READY, false",
            "SHIPPED, DELIVERED, false",
    })
    void reasonIsRequiredOnlyWhenReverting(StateDelivery from, StateDelivery to, boolean expected) {
        assertThat(policy.transitionRequiresReason(from, to)).isEqualTo(expected);
    }

    @Test
    void reasonRulesHandleNullsAndDeletion() {
        assertThat(policy.transitionRequiresReason(null, StateDelivery.READY)).isFalse();
        assertThat(policy.transitionRequiresReason(StateDelivery.READY, null)).isFalse();
        assertThat(policy.deletionRequiresReason()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = StateDelivery.class, names = {"PREPARING", "READY"})
    void allowsStartAndDeleteBeforeDispatch(StateDelivery state) {
        assertThat(policy.canStartIn(state)).isTrue();
        assertThat(policy.canDelete(state)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = StateDelivery.class, names = {"SHIPPED", "DELIVERED"})
    void forbidsStartAndDeleteAfterDispatch(StateDelivery state) {
        assertThat(policy.canStartIn(state)).isFalse();
        assertThat(policy.canDelete(state)).isFalse();
    }
}
