package com.vria.transfer.controller;

import com.vria.transfer.dto.TransferDTO;
import com.vria.transfer.dto.TransferStatusDTO;
import com.vria.transfer.service.RegistrationResult;
import com.vria.transfer.service.TransferRegistrationService;
import com.vria.transfer.service.TransferService;
import com.vria.users.model.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
@Tag(name = "Transferencias", description = "Comprobantes de pago por transferencia")
@PreAuthorize("hasAnyRole('ADMIN', 'COMMERCIAL_ADVISOR')")
public class TransferController {

    private final TransferService transferService;
    private final TransferRegistrationService registrationService;

    @GetMapping
    public ResponseEntity<List<TransferDTO>> findAll() {
        return ResponseEntity.ok(transferService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransferDTO> findById(@PathVariable Long id) {
        return ResponseEntity.ok(transferService.findById(id));
    }

    @PostMapping
    public ResponseEntity<TransferDTO> create(@Valid @RequestBody TransferDTO dto,
                                              @RequestHeader("Idempotency-Key") String idempotencyKey,
                                              @AuthenticationPrincipal User user) {
        RegistrationResult result = registrationService.register(dto, idempotencyKey, user);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.transfer());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TransferDTO> updateStatus(@PathVariable Long id,
                                                    @Valid @RequestBody TransferStatusDTO dto) {
        return ResponseEntity.ok(transferService.updateStatus(id, dto.status()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        transferService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
