package com.vria.receipt.extraction;

import com.sun.net.httpserver.HttpServer;
import com.vria.receipt.enums.ReceiptFileType;
import com.vria.receipt.model.ExtractedData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** El microservicio se simula con un servidor HTTP local: no se llama a ningún servicio real. */
class AiServiceReceiptExtractorTest {

    private static final byte[] PDF = "%PDF-1.7 contenido".getBytes(StandardCharsets.UTF_8);

    private HttpServer server;
    private ExecutorService executor;
    private volatile int status = 200;
    private volatile String responseBody = "{}";
    private volatile long delayMillis;
    private final AtomicReference<String> receivedKey = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedProtocol = new AtomicReference<>();
    private final AtomicReference<String> receivedUpgrade = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.createContext("/extract", exchange -> {
            receivedKey.set(exchange.getRequestHeaders().getFirst("X-Internal-Key"));
            receivedUpgrade.set(exchange.getRequestHeaders().getFirst("Upgrade"));
            receivedProtocol.set(exchange.getProtocol());
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    private AiServiceReceiptExtractor extractor(String url) {
        return new AiServiceReceiptExtractor(
                new AiServiceProperties(url, "clave-interna", Duration.ofSeconds(1), Duration.ofMillis(500)),
                new AiReceiptResponseMapper());
    }

    private AiServiceReceiptExtractor extractor() {
        return extractor("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test
    void sendsTheFileWithTheInternalKeyAndReadsTheDraft() {
        responseBody = """
                {"monto":"1250000.0","moneda":"COP","fecha":"2026-11-20","referencia":"M123456",
                 "banco":"Nequi","destino":"00000000000 Bancolombia","confianza":0.95,"requiere_revision":false,"advertencias":[]}""";

        ExtractedData data = extractor().extract(PDF, ReceiptFileType.PDF);

        assertThat(data.getAmount()).isEqualByComparingTo("1250000.00");
        assertThat(data.getDate()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(data.getReference()).isEqualTo("M123456");
        assertThat(data.getBank()).isEqualTo("Nequi");
        assertThat(data.getDestination()).isEqualTo("00000000000 Bancolombia");
        assertThat(data.getConfidence()).isEqualByComparingTo("0.950");
        assertThat(data.getRequiresReview()).isFalse();
        assertThat(receivedKey.get()).isEqualTo("clave-interna");
        assertThat(receivedProtocol.get()).isEqualTo("HTTP/1.1");
        assertThat(receivedUpgrade.get()).isNull();
        assertThat(receivedBody.get())
                .contains("name=\"file\"", "filename=\"comprobante.pdf\"", "application/pdf", "%PDF-1.7 contenido");
    }

    @Test
    void acceptsNullFieldsAndDiscardsInvalidValues() {
        responseBody = """
                {"monto":-5,"moneda":"pesos","fecha":"ayer","referencia":null,"banco":"  ","destino":"  ",
                 "confianza":3,"requiere_revision":null,"advertencias":null}""";

        ExtractedData data = extractor().extract(PDF, ReceiptFileType.PDF);

        assertThat(data.getAmount()).isNull();
        assertThat(data.getCurrency()).isNull();
        assertThat(data.getDate()).isNull();
        assertThat(data.getReference()).isNull();
        assertThat(data.getBank()).isNull();
        assertThat(data.getDestination()).isNull();
        assertThat(data.getConfidence()).isEqualByComparingTo("1");
        assertThat(data.getRequiresReview()).isTrue();
        assertThat(data.getWarnings()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"422,422", "415,415", "504,504", "502,502", "500,502", "401,502"})
    void translatesServiceErrors(int serviceStatus, int apiStatus) {
        status = serviceStatus;
        responseBody = "{\"detail\":\"detalle interno\"}";

        assertThatThrownBy(() -> extractor().extract(PDF, ReceiptFileType.PDF))
                .isInstanceOfSatisfying(ReceiptExtractionException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(apiStatus);
                    assertThat(ex.getMessage()).contains("manualmente").doesNotContain("detalle interno");
                });
    }

    @Test
    void readTimeoutIsReportedAsGatewayTimeout() {
        delayMillis = 1500;

        assertThatThrownBy(() -> extractor().extract(PDF, ReceiptFileType.PDF))
                .isInstanceOfSatisfying(ReceiptExtractionException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT));
    }

    @Test
    void unreachableServiceIsReportedAsBadGateway() {
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        server.stop(0);

        assertThatThrownBy(() -> extractor(url).extract(PDF, ReceiptFileType.PDF))
                .isInstanceOfSatisfying(ReceiptExtractionException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void unreadableResponseIsReportedAsBadGateway() {
        responseBody = "esto no es json";

        assertThatThrownBy(() -> extractor().extract(PDF, ReceiptFileType.PDF))
                .isInstanceOfSatisfying(ReceiptExtractionException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }
}
