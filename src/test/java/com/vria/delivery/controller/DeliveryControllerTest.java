package com.vria.delivery.controller;

import com.vria.config.GlobalExceptionHandler;
import com.vria.delivery.dto.DeliveryStateHistoryDTO;
import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.exception.DeliveryWorkflowException;
import com.vria.delivery.service.DeliveryHistoryService;
import com.vria.delivery.service.DeliveryService;
import com.vria.users.enums.TypeRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Prueba la capa HTTP (rutas, parámetros, serialización y traducción de errores).
 * La autorización por rol (@PreAuthorize) no aplica en modo standalone; se cubre en los servicios.
 */
@ExtendWith(MockitoExtension.class)
class DeliveryControllerTest {

    private static final String BASE = "/api/v1/deliveries";

    @Mock private DeliveryService deliveryService;
    @Mock private DeliveryHistoryService historyService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DeliveryController(deliveryService, historyService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static DeliveryStateHistoryDTO entry() {
        return new DeliveryStateHistoryDTO(1L, 5L, "Tienda Sol", DeliveryTraceAction.REVERTED,
                StateDelivery.SHIPPED, StateDelivery.READY, "Cliente ausente", 10L, "Ana Pérez",
                TypeRole.COMMERCIAL_ADVISOR, LocalDateTime.of(2026, 11, 24, 10, 30));
    }

    // --- Historial ----------------------------------------------------------

    @Test
    void historyReturnsSerializedTrail() throws Exception {
        when(historyService.findByDelivery(5L)).thenReturn(List.of(entry()));

        mvc.perform(get(BASE + "/5/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idDelivery").value(5))
                .andExpect(jsonPath("$[0].action").value("REVERTED"))
                .andExpect(jsonPath("$[0].fromState").value("SHIPPED"))
                .andExpect(jsonPath("$[0].toState").value("READY"))
                .andExpect(jsonPath("$[0].reason").value("Cliente ausente"))
                .andExpect(jsonPath("$[0].actorName").value("Ana Pérez"))
                .andExpect(jsonPath("$[0].actorRole").value("COMMERCIAL_ADVISOR"))
                .andExpect(jsonPath("$[0].changedAt").value(containsString("2026-11-24T10:30")));
    }

    @Test
    void historyDeniedReturns403() throws Exception {
        when(historyService.findByDelivery(5L)).thenThrow(new AccessDeniedException("sin acceso"));

        mvc.perform(get(BASE + "/5/history"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void historyOfUnknownDeliveryReturns400() throws Exception {
        when(historyService.findByDelivery(99L)).thenThrow(new IllegalArgumentException("Entrega no encontrada con id: 99"));

        mvc.perform(get(BASE + "/99/history"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Entrega no encontrada con id: 99"));
    }

    @Test
    void nonNumericIdReturns400InsteadOf500() throws Exception {
        mvc.perform(get(BASE + "/abc/history"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("id")));
        verifyNoInteractions(historyService);
    }

    // --- Errores del framework (antes se respondían como 500) -----------------

    @Test
    void unknownRouteReturns404() throws Exception {
        mvc.perform(get(BASE + "/5/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        mvc.perform(put(BASE + "/5/history"))
                .andExpect(status().isMethodNotAllowed());
    }

    // --- Cambio de estado y eliminación ---------------------------------------

    @Test
    void updateStatePassesReasonToService() throws Exception {
        mvc.perform(patch(BASE + "/5/state").param("state", "READY").param("reason", "Cliente ausente"))
                .andExpect(status().isOk());

        verify(deliveryService).updateState(5L, StateDelivery.READY, "Cliente ausente");
    }

    @Test
    void updateStateWithoutReasonIsAllowedAtHttpLevel() throws Exception {
        mvc.perform(patch(BASE + "/5/state").param("state", "SHIPPED")).andExpect(status().isOk());

        verify(deliveryService).updateState(5L, StateDelivery.SHIPPED, null);
    }

    @Test
    void invalidStateReturns400() throws Exception {
        mvc.perform(patch(BASE + "/5/state").param("state", "ENVIADO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("state")));
        verifyNoInteractions(deliveryService);
    }

    @Test
    void missingStateReturns400() throws Exception {
        mvc.perform(patch(BASE + "/5/state"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("state")));
    }

    @Test
    void workflowViolationReturns409() throws Exception {
        when(deliveryService.updateState(any(), any(), any())).thenThrow(new DeliveryWorkflowException("No se puede"));

        mvc.perform(patch(BASE + "/5/state").param("state", "DELIVERED"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("No se puede"));
    }

    @Test
    void deletePassesReasonToService() throws Exception {
        mvc.perform(delete(BASE + "/5").param("reason", "Cliente canceló"))
                .andExpect(status().isNoContent());

        verify(deliveryService).delete(5L, "Cliente canceló");
    }
}
