package com.galileobank.shared.config;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * Escribe un {@code application/problem+json} con el mismo formato que el resto de la API desde los filtros, que
 * corren antes que los controladores y por eso no los alcanza {@code @RestControllerAdvice}. El JSON se compone con
 * textos fijos (nada que venga del cliente), así que no hay riesgo de inyección.
 */
class ProblemJsonWriter {

    private final ObjectProvider<Tracer> tracer;

    ProblemJsonWriter(ObjectProvider<Tracer> tracer) {
        this.tracer = tracer;
    }

    // El contenedor de servlets es dueño del Writer de la respuesta y lo cierra al terminar la petición.
    @SuppressWarnings("resource")
    void write(HttpServletResponse response, HttpStatus status, String code, String detail) throws IOException {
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
