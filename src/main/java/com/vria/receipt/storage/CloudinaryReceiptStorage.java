package com.vria.receipt.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.api.exceptions.NotFound;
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
    public String rename(String publicId, String name) {
        int slash = publicId.lastIndexOf('/');
        String fileName = name + publicId.substring(publicId.lastIndexOf('.'));
        String target = publicId.substring(0, slash + 1) + fileName;
        if (target.equals(publicId)) {
            return publicId;
        }
        try {
            cloudinary.uploader().rename(publicId, target, ObjectUtils.asMap(
                    "resource_type", RESOURCE_TYPE,
                    "type", DELIVERY_TYPE,
                    "overwrite", false,
                    "invalidate", true
            ));
        } catch (Exception ex) {
            log.warn("Fallo al renombrar un comprobante en Cloudinary ({})", ex.getClass().getSimpleName());
            throw new ReceiptStorageException("No fue posible renombrar el comprobante almacenado.");
        }
        updateDisplayName(target, fileName);
        return target;
    }

    // Con carpetas dinámicas, renombrar el public_id no cambia el nombre que muestra Cloudinary
    private void updateDisplayName(String publicId, String displayName) {
        try {
            cloudinary.api().update(publicId, ObjectUtils.asMap(
                    "resource_type", RESOURCE_TYPE,
                    "type", DELIVERY_TYPE,
                    "display_name", displayName
            ));
        } catch (Exception ex) {
            log.warn("No se pudo cambiar el nombre visible de un comprobante ({})", ex.getClass().getSimpleName());
        }
    }

    @Override
    public boolean exists(String publicId) {
        try {
            cloudinary.api().resource(publicId, ObjectUtils.asMap(
                    "resource_type", RESOURCE_TYPE,
                    "type", DELIVERY_TYPE
            ));
            return true;
        } catch (NotFound ex) {
            return false;
        } catch (Exception ex) {
            log.warn("No se pudo consultar un comprobante en Cloudinary ({})", ex.getClass().getSimpleName());
            throw new ReceiptStorageException("No fue posible consultar el comprobante almacenado. Intenta de nuevo.");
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
