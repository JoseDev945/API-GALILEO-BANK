package com.galileobank.shared.config;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Responde 401 y 403 con el mismo formato {@code application/problem+json} que el resto de la API.
 *
 * <p>Los filtros de seguridad corren antes que los controladores, así que {@code @RestControllerAdvice}
 * no los alcanza; por eso se arma aquí la respuesta. El JSON se compone con textos fijos (nada que
 * venga del cliente), por lo que no hay riesgo de inyección.
 */
class ProblemSecurityHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectProvider<Tracer> tracer;

    ProblemSecurityHandlers(ObjectProvider<Tracer> tracer) {
        this.tracer = tracer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        // Cabecera estándar (RFC 6750): le dice al cliente que debe presentar un token Bearer.
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(response, HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO",
                "Tu sesión no es válida o venció. Inicia sesión de nuevo.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        write(response, HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "No tienes permiso para esta operación.");
    }

    // El contenedor de servlets es dueño del Writer de la respuesta y lo cierra al terminar la petición.
    @SuppressWarnings("resource")
    private void write(HttpServletResponse response, HttpStatus status, String code, String detail) throws IOException {
        StringBuilder json = new StringBuilder("{\"type\":\"about:blank\",\"title\":\"")
                .append(status.getReasonPhrase()).append("\",\"status\":").append(status.value())
                .append(",\"detail\":\"").append(detail).append("\",\"code\":\"").append(code).append('"');
        Tracer t = tracer.getIfAvailable();
        Span span = t == null ? null : t.currentSpan();
        if (span != null) {
            json.append(",\"traceId\":\"").append(span.context().traceId()).append('"');
        }
        json.append('}');

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.toString());
    }
}
