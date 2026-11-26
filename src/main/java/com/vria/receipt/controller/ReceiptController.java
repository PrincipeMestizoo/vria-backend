package com.vria.receipt.controller;

import com.vria.config.exception.ApiException;
import com.vria.receipt.dto.ReceiptDTO;
import com.vria.receipt.service.ReceiptUploadResult;
import com.vria.receipt.service.ReceiptUploadService;
import com.vria.users.model.User;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/receipts")
@RequiredArgsConstructor
@Tag(name = "Comprobantes", description = "Subida y lectura asistida de comprobantes de pago")
@PreAuthorize("hasAnyRole('ADMIN', 'COMMERCIAL_ADVISOR')")
public class ReceiptController {

    private final ReceiptUploadService uploadService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReceiptDTO> upload(@RequestPart("file") MultipartFile file,
                                             @AuthenticationPrincipal User user) {
        ReceiptUploadResult result = uploadService.upload(readBytes(file), user);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.receipt());
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No fue posible leer el archivo enviado");
        }
    }
}
