package com.vria.receipt.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.vria.receipt.enums.ReceiptFileType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Guarda los comprobantes en Cloudinary como recursos "authenticated": no existe una URL pública
 * y descargarlos exige una URL firmada que caduca. Se suben como "raw" para conservar los bytes
 * originales (sin transformaciones), tanto en imágenes como en PDF. No se escriben copias en disco.
 * <p>
 * Las excepciones del proveedor no se propagan ni se registran completas: pueden contener la URL firmada.
 */
@Slf4j
@RequiredArgsConstructor
public class CloudinaryReceiptStorage implements ReceiptStorage {

    private static final String RESOURCE_TYPE = "raw";
    private static final String DELIVERY_TYPE = "authenticated";
    private static final long DOWNLOAD_URL_TTL_SECONDS = 60;

    private final Cloudinary cloudinary;
    private final CloudinaryProperties properties;
    private final RestClient restClient;

    @Override
    public String store(byte[] content, ReceiptFileType type) {
        try {
            // En recursos "raw" la extensión forma parte del public_id
            Map<?, ?> response = cloudinary.uploader().upload(content, ObjectUtils.asMap(
                    "resource_type", RESOURCE_TYPE,
                    "type", DELIVERY_TYPE,
                    "folder", properties.receiptsFolder(),
                    "public_id", UUID.randomUUID() + "." + type.getExtension(),
                    "overwrite", false
            ));
            Object publicId = response.get("public_id");
            if (publicId == null) {
                throw new ReceiptStorageException("No fue posible guardar el comprobante. Intenta de nuevo.");
            }
            return publicId.toString();
        } catch (ReceiptStorageException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Fallo al subir un comprobante a Cloudinary ({})", ex.getClass().getSimpleName());
            throw new ReceiptStorageException("No fue posible guardar el comprobante. Intenta de nuevo.");
        }
    }

    @Override
    public byte[] fetch(String publicId) {
        try {
            byte[] content = restClient.get().uri(signedDownloadUri(publicId)).retrieve().body(byte[].class);
            if (content == null || content.length == 0) {
                throw new ReceiptStorageException("El comprobante almacenado está vacío o no está disponible.");
            }
            return content;
        } catch (ReceiptStorageException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Fallo al descargar un comprobante de Cloudinary ({})", ex.getClass().getSimpleName());
            throw new ReceiptStorageException("No fue posible leer el comprobante almacenado. Intenta de nuevo.");
        }
    }

    @Override
    public void delete(String publicId) {
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
                    "resource_type", RESOURCE_TYPE,
                    "type", DELIVERY_TYPE,
                    "invalidate", true
            ));
        } catch (Exception ex) {
            log.warn("Fallo al eliminar un comprobante de Cloudinary ({})", ex.getClass().getSimpleName());
            throw new ReceiptStorageException("No fue posible eliminar el comprobante almacenado.");
        }
    }

    URI signedDownloadUri(String publicId) throws Exception {
        return URI.create(cloudinary.privateDownload(publicId, "", ObjectUtils.asMap(
                "resource_type", RESOURCE_TYPE,
                "type", DELIVERY_TYPE,
                "expires_at", Instant.now().getEpochSecond() + DOWNLOAD_URL_TTL_SECONDS
        )));
    }
}
