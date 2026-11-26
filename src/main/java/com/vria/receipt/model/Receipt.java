package com.vria.receipt.model;

import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.enums.ReceiptStatus;
import com.vria.users.model.User;
import jakarta.persistence.Column;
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

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public boolean isOwnedBy(Long idUser) {
        return uploadedBy.getIdUser().equals(idUser);
    }

    private void transitionTo(ReceiptStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException("Un comprobante no puede pasar de " + status + " a " + target);
        }
        status = target;
    }
}
