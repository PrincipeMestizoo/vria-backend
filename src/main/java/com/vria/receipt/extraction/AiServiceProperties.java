package com.vria.receipt.extraction;

import com.vria.config.RequiredSetting;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "vria.ia")
public record AiServiceProperties(
        String serviceUrl,
        String internalKey,
        @DefaultValue("3s") Duration connectTimeout,
        @DefaultValue("15s") Duration readTimeout
) {

    public AiServiceProperties {
        RequiredSetting.require(serviceUrl, "IA_SERVICE_URL");
        RequiredSetting.require(internalKey, "IA_INTERNAL_KEY");
    }

    @Override
    public String toString() {
        return "AiServiceProperties[serviceUrl=" + serviceUrl + "]";
    }
}
