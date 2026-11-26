package com.vria.receipt.enums;

import java.util.Set;

/**
 * Ciclo de vida de un comprobante. Cada estado declara a cuáles puede pasar (patrón State):
 * <pre>
 *   SUBIDO ──► EXTRAIDO ──► USADO
 *     └──────────────────────▲      (registro manual cuando la IA no pudo leerlo)
 * </pre>
 * USADO solo se abandona al eliminar la transferencia que lo usaba.
 */
public enum ReceiptStatus {

    SUBIDO {
        @Override
        Set<ReceiptStatus> nextStates() {
            return Set.of(EXTRAIDO, USADO);
        }
    },
    EXTRAIDO {
        @Override
        Set<ReceiptStatus> nextStates() {
            return Set.of(USADO);
        }
    },
    USADO {
        @Override
        Set<ReceiptStatus> nextStates() {
            return Set.of(SUBIDO, EXTRAIDO);
        }
    };

    abstract Set<ReceiptStatus> nextStates();

    public boolean canTransitionTo(ReceiptStatus target) {
        return nextStates().contains(target);
    }
}
