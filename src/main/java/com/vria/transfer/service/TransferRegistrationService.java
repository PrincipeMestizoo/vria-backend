package com.vria.transfer.service;

import com.vria.config.exception.ApiException;
import com.vria.receipt.service.ReceiptNamingService;
import com.vria.transfer.dto.TransferDTO;
import com.vria.transfer.support.RequestFingerprint;
import com.vria.users.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Registro idempotente. La clave es única por usuario:
 * <ul>
 *     <li>misma clave y mismos datos: se devuelve la transferencia original, sin crear ni notificar;</li>
 *     <li>misma clave y datos distintos: 409.</li>
 * </ul>
 * No es transaccional: ante una carrera necesita consultar después de que su intento se haya revertido.
 */
@Service
@RequiredArgsConstructor
public class TransferRegistrationService {

    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9_-]{8,100}");

    private final TransferService transferService;
    private final ReceiptNamingService receiptNaming;

    public RegistrationResult register(TransferDTO dto, String idempotencyKey, User actor) {
        if (!VALID_KEY.matcher(idempotencyKey).matches()) {
            throw new IllegalArgumentException(
                    "Idempotency-Key debe tener entre 8 y 100 caracteres (letras, números, '-' o '_'), p. ej. un UUID");
        }
        String requestHash = RequestFingerprint.of(dto);

        // Se revisa antes que los duplicados: un reintento no debe verse como duplicado de sí mismo
        Optional<RegistrationResult> replay = replay(actor, idempotencyKey, requestHash);
        if (replay.isPresent()) {
            return replay.get();
        }
        try {
            TransferDTO created = transferService.create(dto, idempotencyKey, requestHash, actor);
            // Después de confirmar la transacción: el renombrado es externo y no debe revertir el registro
            if (dto.receiptId() != null) {
                receiptNaming.nameAfterTransfer(dto.receiptId(), dto.reference(), dto.dateTransfer().toLocalDate());
            }
            return new RegistrationResult(created, true);
        } catch (ApiException | DataIntegrityViolationException | ConcurrencyFailureException ex) {
            // Una petición simultánea pudo guardar antes: puede ser este mismo envío repetido
            return replay(actor, idempotencyKey, requestHash).orElseThrow(() -> asApiError(ex));
        }
    }

    private Optional<RegistrationResult> replay(User actor, String idempotencyKey, String requestHash) {
        return transferService.findRegistration(actor.getIdUser(), idempotencyKey).map(stored -> {
            if (!stored.requestHash().equals(requestHash)) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "La Idempotency-Key ya se usó con datos diferentes");
            }
            return new RegistrationResult(stored.transfer(), false);
        });
    }

    private static RuntimeException asApiError(RuntimeException ex) {
        if (ex instanceof ApiException) {
            return ex;
        }
        // La restricción única de la base de datos detuvo una escritura simultánea
        return new ApiException(HttpStatus.CONFLICT,
                "No se registró la transferencia: ya existe una igual o el comprobante cambió. Revisa el listado");
    }
}
