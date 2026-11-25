package com.vria.config;

import com.vria.delivery.exception.DeliveryWorkflowException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void accessDeniedMapsToForbidden() {
        var response = handler.handleAccessDenied(new AccessDeniedException("detalle interno"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).containsEntry("status", 403);
        assertThat(response.getBody().get("message")).asString().doesNotContain("detalle interno");
    }

    @Test
    void workflowViolationMapsToConflict() {
        var response = handler.handleDeliveryWorkflow(new DeliveryWorkflowException("No se puede"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).containsEntry("message", "No se puede");
    }

    @Test
    void invalidArgumentMapsToBadRequest() {
        var response = handler.handleIllegalArgument(new IllegalArgumentException("Motivo obligatorio"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
