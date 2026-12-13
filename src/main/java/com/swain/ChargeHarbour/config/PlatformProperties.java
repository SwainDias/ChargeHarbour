package com.swain.ChargeHarbour.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("chargeharbour")
public record PlatformProperties(
        String jwtSecret,
        Duration tokenLifetime,
        List<String> allowedOrigins,
        String adminEmail,
        String adminPassword
) {
    public PlatformProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        if (tokenLifetime == null || tokenLifetime.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalArgumentException("JWT_LIFETIME must be at least one second");
        }
    }
}
