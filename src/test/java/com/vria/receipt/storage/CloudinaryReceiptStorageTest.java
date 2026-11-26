package com.vria.receipt.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CloudinaryReceiptStorageTest {

    private final CloudinaryProperties properties =
            new CloudinaryProperties("demo", "key-123", "secret-456", "vria/transfers");

    private final CloudinaryReceiptStorage storage = new CloudinaryReceiptStorage(
            new Cloudinary(ObjectUtils.asMap("cloud_name", "demo", "api_key", "key-123",
                    "api_secret", "secret-456", "secure", true)),
            properties, RestClient.create());

    @Test
    void downloadUsesASignedExpiringUrlForAuthenticatedResources() throws Exception {
        String url = storage.signedDownloadUri("vria/transfers/abc.pdf").toString();

        assertThat(url)
                .startsWith("https://api.cloudinary.com/v1_1/demo/raw/download?")
                .contains("type=authenticated", "signature=", "expires_at=")
                .doesNotContain("secret-456");
    }

    @Test
    void propertiesNeverPrintCredentials() {
        assertThat(properties.toString()).doesNotContain("key-123", "secret-456");
    }

    @Test
    void failsFastWhenAnEnvironmentVariableIsMissing() {
        assertThatThrownBy(() -> new CloudinaryProperties("demo", "key", "${CLOUDINARY_API_SECRET}", "f"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CLOUDINARY_API_SECRET");
    }
}
