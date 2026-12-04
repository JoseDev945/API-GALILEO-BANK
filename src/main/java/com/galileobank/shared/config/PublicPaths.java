package com.galileobank.shared.config;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Rutas que se pueden llamar sin token. Es la <b>única lista</b>: la usan tanto el filtro de
 * seguridad como la documentación OpenAPI, así lo que Swagger marca como protegido es exactamente
 * lo que la API protege.
 *
 * <p>Todo lo que no esté aquí exige un JWT válido (se niega por defecto, no se permite por defecto).
 */
public final class PublicPaths {

    public static final String[] PATTERNS = {
        "/api/v1/auth/**",        // registro, verificación y login: aún no hay token
        "/api/v1/ayuda/**",       // ayuda: se consulta también desde la pantalla de login
        "/api/v1/ubicaciones/**", // sucursales y cajeros: contenido público
        "/actuator/health/**",    // sondas del orquestador
        "/v3/api-docs/**",        // contrato OpenAPI (en prod está apagado)
        "/swagger-ui/**",
        "/swagger-ui.html"
    };

    private static final PathPattern[] COMPILED = compile();

    private PublicPaths() {
    }

    public static boolean matches(String path) {
        PathContainer container = PathContainer.parsePath(path);
        for (PathPattern pattern : COMPILED) {
            if (pattern.matches(container)) {
                return true;
            }
        }
        return false;
    }

    private static PathPattern[] compile() {
        PathPattern[] result = new PathPattern[PATTERNS.length];
        for (int i = 0; i < PATTERNS.length; i++) {
            result[i] = PathPatternParser.defaultInstance.parse(PATTERNS[i]);
        }
        return result;
    }
}
