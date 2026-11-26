package com.vria.receipt.service;

import com.vria.config.exception.ApiException;
import com.vria.config.support.Sha256;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.receipt.mapper.ReceiptMapper;
import com.vria.receipt.model.Receipt;
import com.vria.receipt.repository.ReceiptRepository;
import com.vria.receipt.storage.ReceiptStorage;
import com.vria.receipt.validation.ReceiptFileValidator;
import com.vria.users.model.User;
import com.vria.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReceiptUploadServiceTest {

    private static final byte[] PDF = "%PDF-1.7 contenido".getBytes();
    private static final User USER = User.builder().idUser(4L).build();

    @Mock private ReceiptRepository receiptRepository;
    @Mock private UserRepository userRepository;
    @Mock private ReceiptStorage storage;

    private ReceiptUploadService service;

    @BeforeEach
    void setUp() {
        service = new ReceiptUploadService(receiptRepository, userRepository, storage, new ReceiptFileValidator(),
                new ReceiptMapper(), Clock.fixed(Instant.parse("2026-11-25T15:00:00Z"), ZoneOffset.UTC));
    }

    private Receipt existing() {
        return new ReceiptMapper().toEntity("vria/transfers/a.pdf", USER, ReceiptFileType.PDF,
                Sha256.hex(PDF), PDF.length, Instant.EPOCH);
    }

    @Test
    void storesTheFileAndRegistersItAsUploaded() {
        when(userRepository.getReferenceById(4L)).thenReturn(USER);
        when(storage.store(PDF, ReceiptFileType.PDF)).thenReturn("vria/transfers/a.pdf");
        when(receiptRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        ReceiptUploadResult result = service.upload(PDF, USER);

        ArgumentCaptor<Receipt> saved = ArgumentCaptor.forClass(Receipt.class);
        verify(receiptRepository).saveAndFlush(saved.capture());
        assertThat(result.created()).isTrue();
        assertThat(saved.getValue().getStatus()).isEqualTo(ReceiptStatus.SUBIDO);
        assertThat(saved.getValue().getUploadedBy()).isSameAs(USER);
        assertThat(saved.getValue().getContentHash()).hasSize(64);
    }

    @Test
    void sameFileFromSameUserIsNotUploadedAgain() {
        when(receiptRepository.findByUploadedByIdUserAndContentHash(4L, Sha256.hex(PDF)))
                .thenReturn(Optional.of(existing()));

        when(storage.exists("vria/transfers/a.pdf")).thenReturn(true);

        assertThat(service.upload(PDF, USER).created()).isFalse();

        verify(storage, never()).store(any(), any());
        verify(receiptRepository, never()).saveAndFlush(any());
    }

    @Test
    void aFileMissingFromTheStorageIsUploadedAgain() {
        Receipt receipt = existing();
        when(receiptRepository.findByUploadedByIdUserAndContentHash(4L, Sha256.hex(PDF)))
                .thenReturn(Optional.of(receipt));
        when(storage.exists("vria/transfers/a.pdf")).thenReturn(false);
        when(storage.store(PDF, ReceiptFileType.PDF)).thenReturn("vria/transfers/b.pdf");

        assertThat(service.upload(PDF, USER).created()).isFalse();

        assertThat(receipt.getPublicId()).isEqualTo("vria/transfers/b.pdf");
        verify(receiptRepository).saveAndFlush(receipt);
    }

    @Test
    void concurrentDuplicateDiscardsTheExtraFileAndReturnsTheWinner() {
        when(receiptRepository.findByUploadedByIdUserAndContentHash(4L, Sha256.hex(PDF)))
                .thenReturn(Optional.empty(), Optional.of(existing()));
        when(userRepository.getReferenceById(4L)).thenReturn(USER);
        when(storage.store(PDF, ReceiptFileType.PDF)).thenReturn("vria/transfers/b.pdf");
        when(receiptRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk"));

        assertThat(service.upload(PDF, USER).created()).isFalse();

        verify(storage).delete("vria/transfers/b.pdf");
    }

    @Test
    void databaseFailureRemovesTheStoredFile() {
        when(userRepository.getReferenceById(4L)).thenReturn(USER);
        when(storage.store(PDF, ReceiptFileType.PDF)).thenReturn("vria/transfers/a.pdf");
        when(receiptRepository.saveAndFlush(any())).thenThrow(new IllegalStateException("sin base de datos"));

        assertThatThrownBy(() -> service.upload(PDF, USER)).isInstanceOf(IllegalStateException.class);

        verify(storage).delete("vria/transfers/a.pdf");
    }

    @Test
    void invalidFileNeverReachesTheStorage() {
        assertThatThrownBy(() -> service.upload("texto".getBytes(), USER)).isInstanceOf(ApiException.class);

        verifyNoInteractions(storage, receiptRepository);
    }
}
