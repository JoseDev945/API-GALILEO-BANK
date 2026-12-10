package com.galileobank.shared.config;

import io.micrometer.tracing.Tracer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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

    private final ProblemJsonWriter problems;

    ProblemSecurityHandlers(ObjectProvider<Tracer> tracer) {
        this.problems = new ProblemJsonWriter(tracer);
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        // Cabecera estándar (RFC 6750): le dice al cliente que debe presentar un token Bearer.
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        problems.write(response, HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO",
                "Tu sesión no es válida o venció. Inicia sesión de nuevo.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        problems.write(response, HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "No tienes permiso para esta operación.");
    }
}
