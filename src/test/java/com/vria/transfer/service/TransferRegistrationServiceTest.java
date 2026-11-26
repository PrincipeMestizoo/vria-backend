package com.vria.transfer.service;

import com.vria.config.exception.ApiException;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.mapper.ReceiptMapper;
import com.vria.receipt.model.ExtractedData;
import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import com.vria.receipt.service.ReceiptAccess;
import com.vria.receipt.service.ReceiptNamingService;
import com.vria.transfer.activity.TransferActivityNotifier;
import com.vria.transfer.dto.TransferDTO;
import com.vria.transfer.enums.TransferOrigin;
import com.vria.transfer.enums.TransferStatus;
import com.vria.transfer.mapper.TransferMapper;
import com.vria.transfer.model.Transfer;
import com.vria.transfer.repository.TransferRepository;
import com.vria.transfer.support.RequestFingerprint;
import com.vria.transfer.validation.DuplicateTransferException;
import com.vria.transfer.validation.DuplicateTransferRule;
import com.vria.transfer.validation.ReceiptAvailableRule;
import com.vria.transfer.validation.TransferDateRule;
import com.vria.users.model.User;
import com.vria.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Registro idempotente y reglas de validación juntos; solo los repositorios están simulados. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransferRegistrationServiceTest {

    private static final String KEY = "0b0e7c1a-1111-4222-8333-944445555666";
    private static final UUID RECEIPT_ID = UUID.fromString("7d9b6c1e-0000-4000-8000-000000000001");
    private static final User OWNER = User.builder().idUser(4L).name("Ana").lastName("Pérez").build();
    private static final User OTHER = User.builder().idUser(9L).name("Luis").lastName("Díaz").build();
    private static final Instant NOW = Instant.parse("2026-11-25T15:00:00Z");

    @Mock private TransferRepository transferRepository;
    @Mock private UserRepository userRepository;
    @Mock private ReceiptRepository receiptRepository;
    @Mock private TransferActivityNotifier activityNotifier;
    @Mock private ReceiptNamingService receiptNaming;

    private TransferService transferService;
    private TransferRegistrationService service;
    private Receipt receipt;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        transferService = new TransferService(transferRepository, userRepository,
                new ReceiptAccess(receiptRepository), new TransferMapper(), activityNotifier,
                List.of(new ReceiptAvailableRule(), new TransferDateRule(clock),
                        new DuplicateTransferRule(transferRepository)),
                clock);
        service = new TransferRegistrationService(transferService, receiptNaming);
        receipt = new ReceiptMapper().toEntity("vria/transfers/a.pdf", OWNER, ReceiptFileType.PDF, "hash", 4, NOW);
        when(receiptRepository.findById(RECEIPT_ID)).thenReturn(Optional.of(receipt));
        when(userRepository.getReferenceById(4L)).thenReturn(OWNER);
        when(transferRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static TransferDTO request(String amount, UUID receiptId) {
        // El cliente intenta fijar campos de solo lectura
        return new TransferDTO(99L, new BigDecimal(amount), "Cuenta 123", LocalDateTime.of(2026, 11, 20, 9, 30),
                "Tienda Sol", " Bancolombia ", " #M 123 ", null, receiptId, null, null, Instant.EPOCH, 9L, "otro");
    }

    private Transfer savedTransfer() {
        ArgumentCaptor<Transfer> saved = ArgumentCaptor.forClass(Transfer.class);
        verify(transferRepository).save(saved.capture());
        return saved.getValue();
    }

    private void assertStatus(Runnable action, HttpStatus expected) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(expected));
    }

    @Test
    void statusCanBeChangedAndCorrectedAndNotifiesOnlyRealChanges() {
        Transfer transfer = Transfer.builder().idTransfer(1L).status(TransferStatus.PENDIENTE_CONCILIACION).build();
        when(transferRepository.findById(1L)).thenReturn(Optional.of(transfer));

        assertThat(transferService.updateStatus(1L, TransferStatus.RECIBIDO).status())
                .isEqualTo(TransferStatus.RECIBIDO);
        transferService.updateStatus(1L, TransferStatus.RECIBIDO);
        assertThat(transferService.updateStatus(1L, TransferStatus.RECHAZADO).status())
                .isEqualTo(TransferStatus.RECHAZADO);

        verify(activityNotifier, times(2)).statusChanged(transfer);
    }

    @Test
    void createsPendingWebTransferFromServerDataAndUsesTheReceipt() {
        RegistrationResult result = service.register(request("1250000", RECEIPT_ID), KEY, OWNER);

        Transfer saved = savedTransfer();
        assertThat(result.created()).isTrue();
        assertThat(saved.getIdTransfer()).isNull();
        assertThat(saved.getStatus()).isEqualTo(TransferStatus.PENDIENTE_CONCILIACION);
        assertThat(saved.getOrigin()).isEqualTo(TransferOrigin.WEB);
        assertThat(saved.getRegisteredBy()).isSameAs(OWNER);
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getCurrency()).isEqualTo("COP");
        assertThat(saved.getAmount()).isEqualTo(new BigDecimal("1250000.00"));
        assertThat(saved.getReferenceKey()).isEqualTo("M123");
        assertThat(saved.getBankKey()).isEqualTo("BANCOLOMBIA");
        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.USADO);
        verify(activityNotifier).created(saved);
    }

    @Test
    void manualEntryWorksAfterTheAiFailed() {
        receipt.startExtraction(NOW);
        receipt.failExtraction(504);

        assertThat(service.register(request("10", RECEIPT_ID), KEY, OWNER).created()).isTrue();
        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.USADO);
    }

    @Test
    void worksWithoutReceipt() {
        assertThat(service.register(request("10", null), KEY, OWNER).created()).isTrue();

        verifyNoInteractions(receiptRepository);
    }

    @Test
    void duplicateByReferenceBankAndAmountIsRejected() {
        when(transferRepository.existsByReferenceKeyAndBankKeyAndAmount(
                "M123", "BANCOLOMBIA", new BigDecimal("10.00"))).thenReturn(true);

        assertThatThrownBy(() -> service.register(request("10", RECEIPT_ID), KEY, OWNER))
                .isInstanceOf(DuplicateTransferException.class);

        verify(transferRepository, never()).save(any());
        verifyNoInteractions(activityNotifier);
        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.SUBIDO);
    }

    @Test
    void anotherUsersReceiptIsRejected() {
        when(userRepository.getReferenceById(9L)).thenReturn(OTHER);

        assertThatThrownBy(() -> service.register(request("10", RECEIPT_ID), KEY, OTHER))
                .isInstanceOf(AccessDeniedException.class);

        verify(transferRepository, never()).save(any());
        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.SUBIDO);
    }

    @Test
    void usedReceiptCannotBackASecondTransfer() {
        receipt.markUsed();

        assertStatus(() -> service.register(request("10", RECEIPT_ID), KEY, OWNER), HttpStatus.CONFLICT);
        verify(transferRepository, never()).save(any());
    }

    @Test
    void futureDateIsRejected() {
        TransferDTO base = request("10", null);
        TransferDTO future = new TransferDTO(null, base.amount(), base.destination(),
                LocalDateTime.of(2026, 12, 1, 0, 0), base.nameClient(), base.bank(), base.reference(),
                null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.register(future, KEY, OWNER)).isInstanceOf(IllegalArgumentException.class);
        verify(transferRepository, never()).save(any());
    }

    @Test
    void retryWithSameKeyReturnsTheOriginalWithoutCreatingOrNotifyingAgain() {
        service.register(request("10", RECEIPT_ID), KEY, OWNER);
        Transfer saved = savedTransfer();
        when(transferRepository.findByRegisteredByIdUserAndIdempotencyKey(4L, KEY)).thenReturn(Optional.of(saved));
        when(transferRepository.existsByReferenceKeyAndBankKeyAndAmount(any(), any(), any())).thenReturn(true);

        // "10.00" es el mismo monto que "10": sigue siendo el mismo envío
        RegistrationResult retry = service.register(request("10.00", RECEIPT_ID), KEY, OWNER);

        assertThat(retry.created()).isFalse();
        assertThat(retry.transfer().receiptId()).isEqualTo(receipt.getIdReceipt());
        verify(transferRepository).save(any());
        verify(activityNotifier).created(any());
    }

    @Test
    void sameKeyWithDifferentDataIsAConflict() {
        service.register(request("10", null), KEY, OWNER);
        Transfer saved = savedTransfer();
        when(transferRepository.findByRegisteredByIdUserAndIdempotencyKey(4L, KEY)).thenReturn(Optional.of(saved));

        assertStatus(() -> service.register(request("11", null), KEY, OWNER), HttpStatus.CONFLICT);
        verify(transferRepository, times(1)).save(any());
    }

    @Test
    void simultaneousRetryStoppedByTheDatabaseReturnsTheWinner() {
        Transfer winner = Transfer.builder().idTransfer(1L)
                .requestHash(RequestFingerprint.of(request("10", null))).build();
        when(transferRepository.findByRegisteredByIdUserAndIdempotencyKey(4L, KEY))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(transferRepository.save(any())).thenThrow(new DataIntegrityViolationException("uk"));

        RegistrationResult result = service.register(request("10", null), KEY, OWNER);

        assertThat(result.created()).isFalse();
        assertThat(result.transfer().idTransfer()).isEqualTo(1L);
    }

    @Test
    void simultaneousDuplicateWithAnotherKeyIsAConflict() {
        when(transferRepository.save(any())).thenThrow(new DataIntegrityViolationException("uk"));

        assertStatus(() -> service.register(request("10", null), KEY, OWNER), HttpStatus.CONFLICT);
    }

    @Test
    void invalidIdempotencyKeyIsRejected() {
        assertThatThrownBy(() -> service.register(request("10", null), "corta", OWNER))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(transferRepository);
    }

    @Test
    void deletingTheTransferReleasesTheReceipt() {
        receipt.startExtraction(NOW);
        receipt.completeExtraction(ExtractedData.builder().build(), NOW);
        receipt.markUsed();
        Transfer stored = Transfer.builder().idTransfer(1L).receipt(receipt).build();
        when(transferRepository.findById(1L)).thenReturn(Optional.of(stored));

        transferService.delete(1L);

        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.EXTRAIDO);
        verify(transferRepository).delete(stored);
    }
}
