package com.vria.receipt.model;

import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.users.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Archivo de un comprobante de pago. El archivo vive en Cloudinary como recurso privado;
 * aquí solo se guarda su identificador.
 */
@Entity
@Table(name = "receipts", uniqueConstraints =
        // Idempotencia de la subida: el mismo usuario no registra dos veces el mismo archivo
        @UniqueConstraint(name = "uk_receipts_user_content", columnNames = {"id_user", "content_hash"}))
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Receipt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id_receipt")
    private UUID idReceipt;

    @Column(name = "public_id", nullable = false, length = 255)
    private String publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_user", nullable = false)
    private User uploadedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReceiptStatus status;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    /** SHA-256 del contenido, en hexadecimal. */
    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, length = 10)
    private ReceiptFileType fileType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    // ---- Resultado de la extracción (para borradores y reportes) ----

    @Embedded
    private ExtractedData extractedData;

    @Column(name = "extracted_at")
    private Instant extractedAt;

    @Column(name = "extraction_attempts", nullable = false)
    @ColumnDefault("0")
    private int extractionAttempts;

    /** Marca de "extracción en curso"; evita dos llamadas simultáneas a la IA. */
    @Column(name = "extraction_started_at")
    private Instant extractionStartedAt;

    /** Código HTTP del último intento fallido. */
    @Column(name = "last_extraction_error")
    private Integer lastExtractionError;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public void relocate(String newPublicId) {
        publicId = newPublicId;
    }

    public boolean isOwnedBy(Long idUser) {
        return uploadedBy.getIdUser().equals(idUser);
    }

    public boolean isExtractionInProgress(Instant now, Duration staleAfter) {
        return extractionStartedAt != null && extractionStartedAt.plus(staleAfter).isAfter(now);
    }

    public void startExtraction(Instant now) {
        extractionStartedAt = now;
        extractionAttempts++;
    }

    public void completeExtraction(ExtractedData data, Instant now) {
        transitionTo(ReceiptStatus.EXTRAIDO);
        extractedData = data;
        extractedAt = now;
        extractionStartedAt = null;
        lastExtractionError = null;
    }

    public void failExtraction(int errorStatus) {
        extractionStartedAt = null;
        lastExtractionError = errorStatus;
    }

    public void markUsed() {
        transitionTo(ReceiptStatus.USADO);
        extractionStartedAt = null;
    }

    /** Deja el comprobante disponible de nuevo al eliminar la transferencia que lo usaba. */
    public void release() {
        transitionTo(extractedAt == null ? ReceiptStatus.SUBIDO : ReceiptStatus.EXTRAIDO);
    }

    private void transitionTo(ReceiptStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException("Un comprobante no puede pasar de " + status + " a " + target);
        }
        status = target;
    }
}
