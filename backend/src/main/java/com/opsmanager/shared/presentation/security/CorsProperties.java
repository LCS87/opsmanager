package com.opsmanager.shared.presentation.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Origens permitidas para chamadas do frontend à API (configuráveis por CORS_ALLOWED_ORIGINS). */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
