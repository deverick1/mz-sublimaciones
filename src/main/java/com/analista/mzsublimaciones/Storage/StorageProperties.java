package com.analista.mzsublimaciones.Storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String provider,
        String localDirectory,
        String publicBaseUrl,
        S3Properties s3
) {
    public record S3Properties(
            String endpoint,
            String region,
            String bucket,
            String accessKey,
            String secretKey,
            boolean pathStyleAccess
    ) {
    }
}
