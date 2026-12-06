package com.galileobank.shared.web;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.ConflictException;
import com.galileobank.shared.domain.DomainException;
import com.galileobank.shared.domain.ForbiddenException;
import com.galileobank.shared.domain.UnauthorizedException;
import com.galileobank.shared.domain.NotFoundException;
import com.galileobank.shared.domain.RateLimitedException;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Traduce cualquier error de la API a un único formato: {@code ProblemDetail} (RFC 9457,
 * {@code application/problem+json}).
 *
 * <p>Toda respuesta de error incluye:
 * <ul>
 *   <li>{@code code}: identificador estable para que el front decida qué mostrar;</li>
 *   <li>{@code traceId}: el id de la traza de OpenTelemetry, para que soporte pueda ir
 *       del mensaje que ve el usuario directo a los logs y la traza de esa petición.</li>
 * </ul>
 *
 * <p>Los errores inesperados nunca exponen detalles internos (stack traces, SQL, nombres de
 * clases): se registran completos en el log y el cliente solo recibe un mensaje genérico.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Tracer tracer;

    public GlobalExceptionHandler(Tracer tracer) {
        this.tracer = tracer;
    }

    /** Errores de negocio: el código HTTP depende del tipo de excepción. */
    @ExceptionHandler(DomainException.class)
    ResponseEntity<Object> handleDomain(DomainException ex) {
        HttpStatus status = switch (ex) {
            case NotFoundException e -> HttpStatus.NOT_FOUND;
            case ConflictException e -> HttpStatus.CONFLICT;
            case BusinessRuleException e -> HttpStatus.UNPROCESSABLE_CONTENT;
            case RateLimitedException e -> HttpStatus.TOO_MANY_REQUESTS;
            case UnauthorizedException e -> HttpStatus.UNAUTHORIZED;
            case ForbiddenException e -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.BAD_REQUEST;
        };
        ProblemDetail problem = problem(status, ex.code(), ex.getMessage());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(status);
        if (ex instanceof RateLimitedException limited) {
            // Cuántos segundos esperar: en la cabecera estándar y también en el cuerpo para el front.
            long seconds = Math.max(1, limited.retryAfter().toSeconds());
            problem.setProperty("retryAfterSeconds", seconds);
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
        }
        return response.body(problem);
    }

    /** Validación de parámetros sueltos (@RequestParam, @PathVariable con restricciones). */
    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex) {
        List<FieldError> errors = ex.getConstraintViolations().stream()
                .map(v -> new FieldError(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        return validationResponse(errors);
    }

    /** Validación del cuerpo (@Valid): devuelve cada campo inválido con su mensaje. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new FieldError(e.getField(), e.getDefaultMessage()))
                .toList();
        return validationResponse(errors);
    }

    /** Red de seguridad: cualquier error no previsto. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex) {
        log.error("Error inesperado procesando la petición", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                "Ocurrió un error inesperado. Si persiste, contacta a soporte indicando el traceId.");
    }

    /**
     * Los errores propios de Spring MVC (JSON mal formado, método no permitido, etc.) pasan por
     * aquí: se les añade {@code code} y {@code traceId} para que tengan el mismo formato.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            enrich(problem, "PETICION_INVALIDA");
        }
        return response;
    }

    private ResponseEntity<Object> validationResponse(List<FieldError> errors) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "VALIDACION_FALLIDA",
                "Hay campos con datos inválidos. Revisa la lista de errores.");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    private ResponseEntity<Object> respond(HttpStatus status, String code, String detail) {
        return ResponseEntity.status(status).body(problem(status, code, detail));
    }

    private ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        enrich(problem, code);
        return problem;
    }

    /** Añade {@code code} (si no lo tiene) y {@code traceId} (si hay una traza activa). */
    private void enrich(ProblemDetail problem, String defaultCode) {
        if (problem.getProperties() == null || !problem.getProperties().containsKey("code")) {
            problem.setProperty("code", defaultCode);
        }
        Span span = tracer.currentSpan();
        if (span != null) {
            problem.setProperty("traceId", span.context().traceId());
        }
    }

    /** Un campo inválido del cuerpo de la petición. */
    public record FieldError(String field, String message) {
    }
}
