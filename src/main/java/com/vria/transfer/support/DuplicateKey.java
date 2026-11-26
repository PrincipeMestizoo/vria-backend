package com.vria.transfer.support;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Forma canónica de la referencia y el banco para detectar duplicados:
 * ignora mayúsculas, tildes, espacios y el "#" inicial.
 */
public final class DuplicateKey {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern LEADING_HASH = Pattern.compile("^#+");

    private DuplicateKey() {
    }

    public static String of(String value) {
        String withoutAccents = DIACRITICS.matcher(Normalizer.normalize(value, Normalizer.Form.NFD)).replaceAll("");
        String compact = SPACES.matcher(withoutAccents).replaceAll("");
        return LEADING_HASH.matcher(compact).replaceFirst("").toUpperCase(Locale.ROOT);
    }
}
