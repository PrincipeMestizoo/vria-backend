package com.vria.receipt.extraction;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AiServiceWiringTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(
            AiServiceConfig.class, AiReceiptResponseMapper.class, AiServiceReceiptExtractor.class);

    @Test
    void createsTheExtractorWithA15SecondReadTimeoutByDefault() {
        runner.withPropertyValues("vria.ia.service-url=http://localhost:8000", "vria.ia.internal-key=k")
                .run(context -> {
                    assertThat(context).hasSingleBean(ReceiptExtractor.class);
                    assertThat(context.getBean(AiServiceProperties.class).readTimeout())
                            .isEqualTo(Duration.ofSeconds(15));
                });
    }

    @Test
    void doesNotStartWithoutTheServiceSettings() {
        runner.run(context -> assertThat(context).hasFailed());
    }
}
