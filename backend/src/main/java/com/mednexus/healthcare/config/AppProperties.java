package com.mednexus.healthcare.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Cors cors,
        Storage storage,
        Ai ai,
        Notifications notifications,
        Seed seed
) {
    public record Jwt(String secret, long accessTokenExpirationMs, long refreshTokenExpirationMs) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Storage(String rootDir) {
    }

    public record Ai(String apiKey, String baseUrl, String model, int timeoutSeconds) {
    }

    public record Notifications(boolean emailEnabled, String fromEmail, boolean fcmEnabled, String fcmServerKey) {
    }

    public record Seed(boolean enabled, String demoPassword) {
    }
}
