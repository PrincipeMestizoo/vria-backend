package com.vria.receipt.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Lo que leyó la IA, tal cual. No se modifica cuando el usuario corrige los datos al confirmar,
 * para que los reportes puedan comparar la lectura con la transferencia registrada.
 */
@Embeddable
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ExtractedData {

    @Column(name = "ai_amount", precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "ai_currency", length = 3)
    private String currency;

    @Column(name = "ai_date")
    private LocalDate date;

    @Column(name = "ai_reference", length = 100)
    private String reference;

    @Column(name = "ai_bank", length = 100)
    private String bank;

    @Column(name = "ai_destination", length = 150)
    private String destination;

    @Column(name = "ai_confidence", precision = 4, scale = 3)
    private BigDecimal confidence;

    @Column(name = "ai_requires_review")
    private Boolean requiresReview;

    @Convert(converter = WarningsConverter.class)
    @Column(name = "ai_warnings", columnDefinition = "text")
    private List<String> warnings;
}
