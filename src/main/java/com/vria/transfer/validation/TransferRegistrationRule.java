package com.vria.transfer.validation;

/**
 * Eslabón de la cadena de validación de una transferencia nueva (Chain of Responsibility).
 * Cada regla deja continuar o corta la cadena lanzando una excepción. Para agregar una regla
 * basta con crear un componente y darle su posición con {@code @Order}.
 */
public interface TransferRegistrationRule {

    void check(TransferCandidate candidate);
}
