package com.vria.receipt.extraction;

import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.model.ExtractedData;

/**
 * Puerto de lectura de comprobantes. Las implementaciones lanzan {@link ReceiptExtractionException}
 * cuando no pueden entregar un resultado.
 */
public interface ReceiptExtractor {

    ExtractedData extract(byte[] content, ReceiptFileType type);
}
