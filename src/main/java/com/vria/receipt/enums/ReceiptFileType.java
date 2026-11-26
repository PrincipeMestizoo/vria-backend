package com.vria.receipt.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

/**
 * Formatos admitidos para un comprobante. El tipo se detecta por los primeros bytes del archivo:
 * ni el nombre ni el Content-Type que envía el cliente son confiables.
 */
@Getter
@RequiredArgsConstructor
public enum ReceiptFileType {

    JPEG("image/jpeg", "jpg") {
        @Override
        boolean matches(byte[] content) {
            return hasBytesAt(content, 0, 0xFF, 0xD8, 0xFF);
        }
    },
    PNG("image/png", "png") {
        @Override
        boolean matches(byte[] content) {
            return hasBytesAt(content, 0, 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n');
        }
    },
    WEBP("image/webp", "webp") {
        @Override
        boolean matches(byte[] content) {
            return hasBytesAt(content, 0, 'R', 'I', 'F', 'F') && hasBytesAt(content, 8, 'W', 'E', 'B', 'P');
        }
    },
    PDF("application/pdf", "pdf") {
        @Override
        boolean matches(byte[] content) {
            return hasBytesAt(content, 0, '%', 'P', 'D', 'F');
        }
    };

    private final String mimeType;
    private final String extension;

    abstract boolean matches(byte[] content);

    public static Optional<ReceiptFileType> detect(byte[] content) {
        return Arrays.stream(values()).filter(type -> type.matches(content)).findFirst();
    }

    private static boolean hasBytesAt(byte[] content, int offset, int... signature) {
        if (content.length < offset + signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (content[offset + i] != (byte) signature[i]) {
                return false;
            }
        }
        return true;
    }
}
