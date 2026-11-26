package com.vria.receipt.storage;

import com.vria.config.RequiredSetting;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "vria.cloudinary")
public record CloudinaryProperties(
        String cloudName,
        String apiKey,
        String apiSecret,
        @DefaultValue("vria/transfers") String receiptsFolder
) {

    public CloudinaryProperties {
        RequiredSetting.require(cloudName, "CLOUDINARY_CLOUD_NAME");
        RequiredSetting.require(apiKey, "CLOUDINARY_API_KEY");
        RequiredSetting.require(apiSecret, "CLOUDINARY_API_SECRET");
    }

    // Evita que las credenciales terminen en un log por imprimir el objeto
    @Override
    public String toString() {
        return "CloudinaryProperties[cloudName=" + cloudName + ", receiptsFolder=" + receiptsFolder + "]";
    }
}
