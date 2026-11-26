package com.vria.receipt.service;

import com.vria.config.exception.ApiException;
import com.vria.receipt.dto.ReceiptDraftDTO;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.extraction.ExtractionFailure;
import com.vria.receipt.extraction.ReceiptExtractionException;
import com.vria.receipt.extraction.ReceiptExtractor;
import com.vria.receipt.mapper.ReceiptMapper;
import com.vria.receipt.model.ExtractedData;
import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import com.vria.receipt.storage.ReceiptStorage;
import com.vria.receipt.storage.ReceiptStorageException;
import com.vria.users.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Servicio y pasos transaccionales juntos, con la IA y el almacenamiento simulados. */
@ExtendWith(MockitoExtension.class)
class ReceiptExtractionServiceTest {

    private static final UUID ID = UUID.fromString("7d9b6c1e-0000-4000-8000-000000000001");
    private static final User OWNER = User.builder().idUser(4L).build();
    private static final User OTHER = User.builder().idUser(9L).build();
    private static final Instant NOW = Instant.parse("2026-11-25T15:00:00Z");
    private static final byte[] CONTENT = "%PDF".getBytes();

    @Mock private ReceiptRepository receiptRepository;
    @Mock private ReceiptStorage storage;
    @Mock private ReceiptExtractor extractor;

    private final ReceiptMapper mapper = new ReceiptMapper();
    private ReceiptExtractionService service;
    private Receipt receipt;

    @BeforeEach
    void setUp() {
        ReceiptExtractionStore store = new ReceiptExtractionStore(receiptRepository,
                new ReceiptAccess(receiptRepository), mapper, Clock.fixed(NOW, ZoneOffset.UTC));
        service = new ReceiptExtractionService(store, storage, extractor);
        receipt = mapper.toEntity("vria/transfers/a.pdf", OWNER, ReceiptFileType.PDF, "hash", 4, NOW);
        when(receiptRepository.findById(ID)).thenReturn(Optional.of(receipt));
    }

    private static ExtractedData data() {
        return ExtractedData.builder().amount(new BigDecimal("50000.00")).reference("M1").bank("Nequi")
                .destination("00000000000 Bancolombia")
                .confidence(new BigDecimal("0.900")).requiresReview(false).warnings(List.of()).build();
    }

    private void aiAnswers() {
        when(storage.fetch("vria/transfers/a.pdf")).thenReturn(CONTENT);
        when(extractor.extract(CONTENT, ReceiptFileType.PDF)).thenReturn(data());
    }

    @Test
    void successfulReadingMarksTheReceiptAsExtracted() {
        aiAnswers();

        ReceiptDraftDTO draft = service.extract(ID, OWNER);

        assertThat(draft.status()).isEqualTo(ReceiptStatus.EXTRAIDO);
        assertThat(draft.amount()).isEqualByComparingTo("50000");
        assertThat(draft.requiresReview()).isFalse();
        assertThat(receipt.getExtractedAt()).isEqualTo(NOW);
        assertThat(receipt.getExtractionAttempts()).isEqualTo(1);
    }

    @Test
    void repeatingTheRequestReturnsTheSavedDraftWithoutCallingTheAiAgain() {
        aiAnswers();
        ReceiptDraftDTO first = service.extract(ID, OWNER);

        assertThat(service.extract(ID, OWNER)).isEqualTo(first);

        verify(extractor).extract(any(), any());
        assertThat(receipt.getExtractionAttempts()).isEqualTo(1);
    }

    /** Cubre 422, 502, timeout y formato rechazado: el comprobante queda disponible. */
    @ParameterizedTest
    @EnumSource(ExtractionFailure.class)
    void aiFailureKeepsTheReceiptUsableAndAllowsRetry(ExtractionFailure failure) {
        when(storage.fetch(any())).thenReturn(CONTENT);
        when(extractor.extract(any(), any()))
                .thenThrow(new ReceiptExtractionException(failure))
                .thenReturn(data());

        assertThatThrownBy(() -> service.extract(ID, OWNER))
                .isInstanceOfSatisfying(ReceiptExtractionException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(failure.getStatus()));

        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.SUBIDO);
        assertThat(receipt.getExtractionStartedAt()).isNull();
        assertThat(receipt.getLastExtractionError()).isEqualTo(failure.getStatus().value());
        assertThat(service.extract(ID, OWNER).status()).isEqualTo(ReceiptStatus.EXTRAIDO);
    }

    @Test
    void storageFailureAlsoReleasesTheReceipt() {
        when(storage.fetch(any())).thenThrow(new ReceiptStorageException("sin almacenamiento"));

        assertThatThrownBy(() -> service.extract(ID, OWNER)).isInstanceOf(ReceiptStorageException.class);

        assertThat(receipt.getExtractionStartedAt()).isNull();
        verifyNoInteractions(extractor);
    }

    @Test
    void anotherUsersReceiptIsRejectedBeforeReadingIt() {
        assertThatThrownBy(() -> service.extract(ID, OTHER)).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(storage, extractor);
        assertThat(receipt.getExtractionAttempts()).isZero();
    }

    @Test
    void secondRequestWhileReadingIsRejected() {
        receipt.startExtraction(NOW.minusSeconds(5));

        assertConflict();
        verifyNoInteractions(storage, extractor);
    }

    @Test
    void abandonedClaimCanBeTakenAgain() {
        receipt.startExtraction(NOW.minus(ReceiptExtractionStore.CLAIM_TTL).minusSeconds(1));
        aiAnswers();

        assertThat(service.extract(ID, OWNER).status()).isEqualTo(ReceiptStatus.EXTRAIDO);
    }

    private void assertConflict() {
        assertThatThrownBy(() -> service.extract(ID, OWNER))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
