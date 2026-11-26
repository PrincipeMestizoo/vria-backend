package com.vria.receipt.extraction;

import com.vria.receipt.model.ExtractedData;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Traduce la respuesta de la IA al dominio. La IA no es confiable: todo valor que no cumpla
 * los límites del esquema se descarta para que el usuario lo escriba.
 */
@Component
class AiReceiptResponseMapper {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");
    private static final int MAX_TEXT = 100;
    private static final int MAX_DESTINATION = 150;
    private static final int MAX_WARNINGS = 20;

    ExtractedData toExtractedData(AiReceiptResponse response) {
        return ExtractedData.builder()
                .amount(amount(response.monto()))
                .currency(currency(response.moneda()))
                .date(date(response.fecha()))
                .reference(text(response.referencia(), MAX_TEXT))
                .bank(text(response.banco(), MAX_TEXT))
                .destination(text(response.destino(), MAX_DESTINATION))
                .confidence(confidence(response.confianza()))
                // Ante la duda se pide revisión
                .requiresReview(!Boolean.FALSE.equals(response.requiereRevision()))
                .warnings(response.advertencias() == null ? List.of() : response.advertencias().stream()
                        .filter(Objects::nonNull)
                        .limit(MAX_WARNINGS)
                        .toList())
                .build();
    }

    private static BigDecimal amount(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal rounded = value.setScale(2, RoundingMode.HALF_UP);
        return rounded.signum() > 0 && rounded.compareTo(MAX_AMOUNT) <= 0 ? rounded : null;
    }

    private static String currency(String value) {
        if (value == null) {
            return null;
        }
        String code = value.trim().toUpperCase(Locale.ROOT);
        return CURRENCY_CODE.matcher(code).matches() ? code : null;
    }

    private static LocalDate date(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    // Se descarta en vez de recortar: una referencia o una cuenta truncada sería un dato falso
    private static String text(String value, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            return null;
        }
        return value.strip();
    }

    private static BigDecimal confidence(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.max(BigDecimal.ZERO).min(BigDecimal.ONE).setScale(3, RoundingMode.HALF_UP);
    }
}
