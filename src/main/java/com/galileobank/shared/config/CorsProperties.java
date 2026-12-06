package com.galileobank.shared.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Orígenes que pueden llamar a la API desde un navegador o WebView (Ionic/Capacitor).
 * Se configuran por ambiente con {@code galileo.security.cors.allowed-origins}; vacío = ninguno.
 */
@ConfigurationProperties("galileo.security.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
