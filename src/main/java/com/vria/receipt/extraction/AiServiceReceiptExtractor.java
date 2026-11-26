package com.vria.receipt.extraction;

import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.model.ExtractedData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;

/**
 * Adaptador HTTP hacia el microservicio de IA. Solo registra códigos y tipos de error:
 * nunca el contenido del comprobante, la respuesta ni la clave interna.
 */
@Slf4j
@Component
public class AiServiceReceiptExtractor implements ReceiptExtractor {

    private static final String KEY_HEADER = "X-Internal-Key";

    private final RestClient restClient;
    private final AiReceiptResponseMapper responseMapper;

    public AiServiceReceiptExtractor(AiServiceProperties properties, AiReceiptResponseMapper responseMapper) {
        // HTTP/1.1: el cliente de Java intentaría negociar HTTP/2 y Uvicorn no lo soporta
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(properties.serviceUrl())
                .defaultHeader(KEY_HEADER, properties.internalKey())
                .build();
        this.responseMapper = responseMapper;
    }

    @Override
    public ExtractedData extract(byte[] content, ReceiptFileType type) {
        AiReceiptResponse response = call(content, type);
        if (response == null) {
            throw new ReceiptExtractionException(ExtractionFailure.UNAVAILABLE);
        }
        return responseMapper.toExtractedData(response);
    }

    private AiReceiptResponse call(byte[] content, ReceiptFileType type) {
        try {
            return restClient.post()
                    .uri("/extract")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(multipartBody(content, type))
                    .retrieve()
                    .body(AiReceiptResponse.class);
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 401) {
                log.error("El servicio de IA rechazó la clave interna. Revisa IA_INTERNAL_KEY");
            } else {
                log.warn("El servicio de IA respondió {}", status);
            }
            throw new ReceiptExtractionException(ExtractionFailure.fromServiceStatus(status));
        } catch (RuntimeException ex) {
            ExtractionFailure failure = isTimeout(ex) ? ExtractionFailure.TIMEOUT : ExtractionFailure.UNAVAILABLE;
            log.warn("No se obtuvo respuesta del servicio de IA: {} ({})", failure, ex.getClass().getSimpleName());
            throw new ReceiptExtractionException(failure);
        }
    }

    private static MultiValueMap<String, Object> multipartBody(byte[] content, ReceiptFileType type) {
        ByteArrayResource resource = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "comprobante." + type.getExtension();
            }
        };
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(type.getMimeType()));

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new HttpEntity<>(resource, partHeaders));
        return body;
    }

    private static boolean isTimeout(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            // Una conexión que no se establece cuenta como servicio no disponible
            if (cause instanceof HttpConnectTimeoutException) {
                return false;
            }
            if (cause instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
