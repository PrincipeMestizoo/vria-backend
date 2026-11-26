package com.vria.receipt.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.List;
import java.util.stream.Collectors;

/** Guarda las advertencias como texto, una por línea. */
@Converter
public class WarningsConverter implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> warnings) {
        if (warnings == null || warnings.isEmpty()) {
            return null;
        }
        return warnings.stream().map(warning -> warning.replaceAll("\\R", " ")).collect(Collectors.joining("\n"));
    }

    @Override
    public List<String> convertToEntityAttribute(String column) {
        return column == null || column.isBlank() ? List.of() : column.lines().toList();
    }
}
