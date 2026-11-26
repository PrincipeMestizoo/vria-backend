package com.vria.receipt.service;

import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import com.vria.receipt.storage.ReceiptStorage;
import com.vria.receipt.storage.ReceiptStorageException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReceiptNamingServiceTest {

    private static final UUID ID = UUID.fromString("7d9b6c1e-0000-4000-8000-000000000001");
    private static final LocalDate DATE = LocalDate.of(2026, 11, 25);
    private static final String NAME = "M123_2026-11-25_7d9b6c1e";

    @Mock private ReceiptRepository receiptRepository;
    @Mock private ReceiptStorage storage;
    @InjectMocks private ReceiptNamingService service;

    private final Receipt receipt = Receipt.builder().publicId("vria/transfers/abc.pdf").build();

    @Test
    void buildsASafeNameFromReferenceAndDate() {
        assertThat(ReceiptNamingService.fileName(ID, " Núm. 00/45#A ", DATE))
                .isEqualTo("Num-00-45-A_2026-11-25_7d9b6c1e");
        assertThat(ReceiptNamingService.fileName(ID, "###", DATE)).startsWith("comprobante_");
    }

    @Test
    void savesTheNewIdentifier() {
        when(receiptRepository.findById(ID)).thenReturn(Optional.of(receipt));
        when(storage.rename("vria/transfers/abc.pdf", NAME)).thenReturn("vria/transfers/" + NAME + ".pdf");

        service.nameAfterTransfer(ID, "M123", DATE);

        assertThat(receipt.getPublicId()).isEqualTo("vria/transfers/" + NAME + ".pdf");
        verify(receiptRepository).saveAndFlush(receipt);
    }

    @Test
    void aStorageFailureDoesNotPropagate() {
        when(receiptRepository.findById(ID)).thenReturn(Optional.of(receipt));
        when(storage.rename(any(), any())).thenThrow(new ReceiptStorageException("x"));

        assertThatCode(() -> service.nameAfterTransfer(ID, "M123", DATE)).doesNotThrowAnyException();
        verify(receiptRepository, never()).saveAndFlush(any());
    }

    @Test
    void restoresTheFileNameWhenSavingFails() {
        when(receiptRepository.findById(ID)).thenReturn(Optional.of(receipt));
        when(storage.rename("vria/transfers/abc.pdf", NAME)).thenReturn("vria/transfers/" + NAME + ".pdf");
        when(receiptRepository.saveAndFlush(receipt)).thenThrow(new DataIntegrityViolationException("x"));

        service.nameAfterTransfer(ID, "M123", DATE);

        verify(storage).rename("vria/transfers/" + NAME + ".pdf", "abc");
    }
}
