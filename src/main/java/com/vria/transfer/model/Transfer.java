package com.vria.transfer.model;

import com.vria.receipt.model.Receipt;
import com.vria.transfer.enums.TransferOrigin;
import com.vria.transfer.enums.TransferStatus;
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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Registro de una transferencia bancaria recibida como comprobante de pago.
 * <p>
 * Las columnas añadidas admiten null (o tienen valor por defecto) porque ya existen transferencias
 * registradas sin esos datos.
 */
@Entity
@Table(name = "transfers", uniqueConstraints = {
        @UniqueConstraint(name = "uk_transfers_duplicate", columnNames = {"reference_key", "bank_key", "amount"}),
        @UniqueConstraint(name = "uk_transfers_idempotency", columnNames = {"id_user", "idempotency_key"}),
        @UniqueConstraint(name = "uk_transfers_receipt", columnNames = "id_receipt")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_transfer")
    private Long idTransfer;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    @ColumnDefault("'COP'")
    private String currency;

    @Column(name = "destination", nullable = false, length = 150)
    private String destination;

    @Column(name = "date_transfer", nullable = false)
    private LocalDateTime dateTransfer;

    @Column(name = "name_client", nullable = false, length = 150)
    private String nameClient;

    @Column(name = "bank", nullable = false, length = 100)
    private String bank;

    @Column(name = "reference", length = 100)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @ColumnDefault("'PENDIENTE_CONCILIACION'")
    private TransferStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, length = 20)
    @ColumnDefault("'WEB'")
    private TransferOrigin origin;

    /** Comprobante que respalda la transferencia; null en los registros manuales sin archivo. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_receipt")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Receipt receipt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_user")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User registeredBy;

    @Column(name = "created_at")
    private Instant createdAt;

    // ---- Control de duplicados e idempotencia ----

    /** Referencia normalizada, ver {@code DuplicateKey}. */
    @Column(name = "reference_key", length = 100)
    private String referenceKey;

    @Column(name = "bank_key", length = 100)
    private String bankKey;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    /** Huella de la petición original, para distinguir un reintento de una clave reutilizada. */
    @Column(name = "request_hash", length = 64)
    private String requestHash;
}
