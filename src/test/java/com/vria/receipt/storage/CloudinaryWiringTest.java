package com.vria.receipt.storage;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class CloudinaryWiringTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(CloudinaryConfig.class);

    @Test
    void createsTheStorageFromConfiguration() {
        runner.withPropertyValues("vria.cloudinary.cloud-name=demo", "vria.cloudinary.api-key=k",
                        "vria.cloudinary.api-secret=s")
                .run(context -> {
                    assertThat(context).hasSingleBean(ReceiptStorage.class);
                    assertThat(context.getBean(CloudinaryProperties.class).receiptsFolder())
                            .isEqualTo("vria/transfers");
                });
    }

    @Test
    void doesNotStartWithoutCredentials() {
        runner.run(context -> assertThat(context).hasFailed());
    }
}
