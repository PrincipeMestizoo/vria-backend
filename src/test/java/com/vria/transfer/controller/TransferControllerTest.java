package com.vria.transfer.controller;

import com.vria.config.GlobalExceptionHandler;
import com.vria.config.exception.ApiException;
import com.vria.receipt.controller.ReceiptController;
import com.vria.transfer.dto.TransferDTO;
import com.vria.transfer.enums.TransferStatus;
import com.vria.transfer.service.RegistrationResult;
import com.vria.transfer.service.TransferRegistrationService;
import com.vria.transfer.service.TransferService;
import com.vria.transfer.validation.DuplicateTransferException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TransferControllerTest {

    private static final String BASE = "/api/v1/transfers";
    private static final String KEY = "0b0e7c1a-1111-4222-8333-944445555666";
    private static final String BODY = """
            {"amount":1250000.50,"destination":"Cuenta 123","dateTransfer":"2026-11-20T09:30:00",
             "nameClient":"Tienda Sol","bank":"Nequi","reference":"M123"}""";

    @Mock private TransferService transferService;
    @Mock private TransferRegistrationService registrationService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TransferController(transferService, registrationService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post(BASE).header("Idempotency-Key", KEY)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static RegistrationResult result(boolean created) {
        return new RegistrationResult(new TransferDTO(1L, new BigDecimal("1250000.50"), "Cuenta 123", null,
                "Tienda Sol", "Nequi", "M123", "COP", null, null, null, null, null, null), created);
    }

    private ResultActions changeStatus(String body) throws Exception {
        return mvc.perform(patch(BASE + "/1/status").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void statusChangeReturnsTheUpdatedTransfer() throws Exception {
        when(transferService.updateStatus(1L, TransferStatus.RECIBIDO)).thenReturn(new TransferDTO(1L,
                BigDecimal.TEN, "Cuenta 123", null, "Tienda Sol", "Nequi", "M123", "COP", null,
                TransferStatus.RECIBIDO, null, null, null, null));

        changeStatus("{\"status\":\"RECIBIDO\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECIBIDO"));
    }

    @Test
    void missingOrUnknownStatusReturns400() throws Exception {
        changeStatus("{}").andExpect(status().isBadRequest());
        changeStatus("{\"status\":\"APROBADO\"}").andExpect(status().isBadRequest());
        verifyNoInteractions(transferService);
    }

    @Test
    void onlyAdminsCanChangeTheStatus() throws Exception {
        PreAuthorize rule = TransferController.class
                .getMethod("updateStatus", Long.class, com.vria.transfer.dto.TransferStatusDTO.class)
                .getAnnotation(PreAuthorize.class);

        assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
    }

    @Test
    void newTransferReturns201() throws Exception {
        when(registrationService.register(any(), eq(KEY), any())).thenReturn(result(true));

        send(BODY).andExpect(status().isCreated()).andExpect(jsonPath("$.amount").value(1250000.50));
    }

    @Test
    void replayReturns200() throws Exception {
        when(registrationService.register(any(), eq(KEY), any())).thenReturn(result(false));

        send(BODY).andExpect(status().isOk());
    }

    @Test
    void duplicateReturns409() throws Exception {
        when(registrationService.register(any(), any(), any())).thenThrow(new DuplicateTransferException());

        send(BODY).andExpect(status().isConflict()).andExpect(jsonPath("$.message").exists());
    }

    @Test
    void anotherUsersReceiptReturns403() throws Exception {
        when(registrationService.register(any(), any(), any())).thenThrow(new AccessDeniedException("ajeno"));

        send(BODY).andExpect(status().isForbidden());
    }

    @Test
    void keyReusedWithOtherDataReturns409() throws Exception {
        when(registrationService.register(any(), any(), any()))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "clave usada"));

        send(BODY).andExpect(status().isConflict());
    }

    @Test
    void missingIdempotencyKeyReturns400() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Falta el encabezado obligatorio 'Idempotency-Key'"));
        verifyNoInteractions(registrationService);
    }

    @Test
    void serverRevalidatesTheFields() throws Exception {
        send("""
                {"amount":10.555,"destination":" ","currency":"pesos"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.destination").exists())
                .andExpect(jsonPath("$.errors.currency").exists())
                .andExpect(jsonPath("$.errors.reference").exists())
                .andExpect(jsonPath("$.errors.dateTransfer").exists());
        verifyNoInteractions(registrationService);
    }

    @Test
    void malformedReceiptIdReturns400() throws Exception {
        send(BODY.replace("\"reference\"", "\"receiptId\":\"abc\",\"reference\""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminsAndAdvisorsCanUseTransfersAndReceipts() {
        for (Class<?> controller : new Class<?>[]{TransferController.class, ReceiptController.class}) {
            assertThat(controller.getAnnotation(PreAuthorize.class).value())
                    .isEqualTo("hasAnyRole('ADMIN', 'COMMERCIAL_ADVISOR')");
        }
    }
}
