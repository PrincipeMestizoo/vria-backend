package com.vria.transfer.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DuplicateKeyTest {

    @Test
    void ignoresCaseAccentsSpacesAndLeadingHash() {
        assertThat(DuplicateKey.of(" #Bogotá  S.A ")).isEqualTo(DuplicateKey.of("BOGOTA S.A"));
    }

    @Test
    void keepsMeaningfulCharacters() {
        assertThat(DuplicateKey.of("M-123")).isNotEqualTo(DuplicateKey.of("M123"));
    }
}
