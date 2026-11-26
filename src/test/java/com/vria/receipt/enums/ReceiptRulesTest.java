package com.vria.receipt.enums;

import com.vria.config.exception.ApiException;
import com.vria.receipt.validation.ReceiptFileValidator;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReceiptRulesTest {

    private final ReceiptFileValidator validator = new ReceiptFileValidator();

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void detectsSupportedTypesByContent() {
        assertThat(validator.validate(bytes("ÿØÿdata"))).isEqualTo(ReceiptFileType.JPEG);
        assertThat(validator.validate(bytes("\u0089PNG\r\n\u001A\ndata"))).isEqualTo(ReceiptFileType.PNG);
        assertThat(validator.validate(bytes("RIFF0000WEBPdata"))).isEqualTo(ReceiptFileType.WEBP);
        assertThat(validator.validate(bytes("%PDF-1.7"))).isEqualTo(ReceiptFileType.PDF);
    }

    @Test
    void rejectsUnsupportedEmptyAndOversizedFiles() {
        assertStatus(bytes("MZ not an image"), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertStatus(bytes("RIFF0000WAVE"), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertStatus(new byte[0], HttpStatus.BAD_REQUEST);
        assertStatus(new byte[(int) ReceiptFileValidator.MAX_BYTES + 1], HttpStatus.PAYLOAD_TOO_LARGE);
    }

    @Test
    void onlyDeclaredStateTransitionsAreAllowed() {
        assertThat(ReceiptStatus.SUBIDO.canTransitionTo(ReceiptStatus.USADO)).isTrue();
        assertThat(ReceiptStatus.EXTRAIDO.canTransitionTo(ReceiptStatus.SUBIDO)).isFalse();
        assertThat(ReceiptStatus.EXTRAIDO.canTransitionTo(ReceiptStatus.EXTRAIDO)).isFalse();
        assertThat(ReceiptStatus.USADO.canTransitionTo(ReceiptStatus.USADO)).isFalse();
    }

    private void assertStatus(byte[] content, HttpStatus expected) {
        assertThatThrownBy(() -> validator.validate(content))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(expected));
    }
}
