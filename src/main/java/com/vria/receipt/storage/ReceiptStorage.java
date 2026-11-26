package com.vria.receipt.storage;

import com.vria.receipt.enums.ReceiptFileType;

/**
 * Puerto de almacenamiento privado de comprobantes. Los servicios dependen de esta abstracción,
 * no del proveedor. Las implementaciones lanzan {@link ReceiptStorageException} si fallan.
 */
public interface ReceiptStorage {

    /** Guarda el archivo sin URL pública y devuelve su identificador en el proveedor. */
    String store(byte[] content, ReceiptFileType type);

    /** Cambia el nombre del archivo (sin extensión) y devuelve su nuevo identificador. */
    String rename(String publicId, String name);

    boolean exists(String publicId);

    byte[] fetch(String publicId);

    void delete(String publicId);
}
