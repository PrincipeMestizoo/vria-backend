package com.vria.config;

import com.vria.delivery.exception.DeliveryWorkflowException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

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

    @Test
    void unknownRouteMapsToNotFoundInsteadOfServerError() {
        var response = handler.handleGeneric(new NoResourceFoundException(HttpMethod.GET, "/api/v1/x", "api/v1/x"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).containsEntry("status", 404);
    }

    @Test
    void unexpectedErrorStillMapsToServerError() {
        var response = handler.handleGeneric(new RuntimeException("boom"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsEntry("message", "Error interno del servidor");
    }
}
