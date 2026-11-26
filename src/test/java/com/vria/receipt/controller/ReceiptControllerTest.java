package com.vria.receipt.controller;

import com.vria.config.GlobalExceptionHandler;
import com.vria.config.exception.ApiException;
import com.vria.receipt.dto.ReceiptDTO;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.service.ReceiptUploadResult;
import com.vria.receipt.service.ReceiptUploadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReceiptControllerTest {

    private static final String BASE = "/api/v1/receipts";
    private static final UUID ID = UUID.fromString("7d9b6c1e-0000-4000-8000-000000000001");

    @Mock private ReceiptUploadService uploadService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReceiptController(uploadService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static MockMultipartFile file() {
        return new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF".getBytes());
    }

    private static ReceiptUploadResult result(boolean created) {
        return new ReceiptUploadResult(new ReceiptDTO(ID, ReceiptStatus.SUBIDO, Instant.EPOCH), created);
    }

    @Test
    void newUploadReturns201() throws Exception {
        when(uploadService.upload(any(), any())).thenReturn(result(true));

        mvc.perform(multipart(BASE).file(file()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptId").value(ID.toString()))
                .andExpect(jsonPath("$.status").value("SUBIDO"));
    }

    @Test
    void repeatedUploadReturns200() throws Exception {
        when(uploadService.upload(any(), any())).thenReturn(result(false));

        mvc.perform(multipart(BASE).file(file())).andExpect(status().isOk());
    }

    @Test
    void unsupportedFormatReturns415() throws Exception {
        when(uploadService.upload(any(), any()))
                .thenThrow(new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formato no soportado"));

        mvc.perform(multipart(BASE).file(file()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.message").value("Formato no soportado"));
    }

    @Test
    void missingFileReturns400() throws Exception {
        mvc.perform(multipart(BASE)).andExpect(status().isBadRequest());
    }
}
