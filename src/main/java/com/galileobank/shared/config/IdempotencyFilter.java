package com.galileobank.shared.config;

import com.galileobank.shared.domain.IdempotencyStore;
import com.galileobank.shared.domain.IdempotencyStore.Begin;
import com.galileobank.shared.domain.IdempotencyStore.StoredResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Hace idempotentes las operaciones que mueven o comprometen dinero: con la cabecera {@code Idempotency-Key}, un
 * reintento (doble toque del botón, reenvío tras un corte de red) devuelve la <b>misma respuesta</b> sin volver a
 * ejecutar la operación, así el dinero nunca se descuenta dos veces.
 *
 * <ul>
 *   <li>Misma clave y misma solicitud ya terminada → se repite la respuesta (cabecera {@code Idempotency-Replayed}).</li>
 *   <li>Misma clave con otra solicitud (otro monto, otro destino) → 422 {@code CLAVE_IDEMPOTENCIA_REUTILIZADA}.</li>
 *   <li>Misma clave mientras la primera aún se procesa → 409 {@code OPERACION_EN_CURSO}.</li>
 *   <li>Solo se recuerdan las respuestas 2xx; un error libera la clave para poder reintentar.</li>
 * </ul>
 *
 * <p>La clave se guarda por cliente (el {@code sub} del JWT), así que nadie puede repetir ni adivinar claves ajenas.
 * Corre después de autenticar: sin sesión válida no hace nada y la seguridad responde 401. Con
 * {@code galileo.idempotency.required=true} la cabecera es obligatoria; por defecto es opcional para no romper a un
 * front que aún no la envía.
 */
class IdempotencyFilter extends OncePerRequestFilter {

    static final String HEADER = "Idempotency-Key";
    static final String REPLAYED_HEADER = "Idempotency-Replayed";

    /** Solo operaciones POST que mueven o comprometen dinero. */
    private static final PathPattern[] PROTECTED = {
        pattern("/api/v1/transferencias"),
        pattern("/api/v1/pagos/programados"),
        pattern("/api/v1/pagos/programados/*/pagar")
    };

    /** 8 a 100 caracteres seguros (un UUID cumple): nada que pueda romper un log o una cabecera. */
    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9_.:-]{8,100}");
    private static final int MAX_BODY_BYTES = 16 * 1024;

    private final IdempotencyStore store;
    private final ProblemJsonWriter problems;
    private final boolean required;

    IdempotencyFilter(IdempotencyStore store, ProblemJsonWriter problems, boolean required) {
        this.store = store;
        this.problems = problems;
        this.required = required;
    }

    private static PathPattern pattern(String value) {
        return PathPatternParser.defaultInstance.parse(value);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        PathContainer path = PathContainer.parsePath(request.getRequestURI());
        for (PathPattern candidate : PROTECTED) {
            if (candidate.matches(path)) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            chain.doFilter(request, response); // la seguridad responde 401; aquí no hay nada que proteger
            return;
        }
        String key = request.getHeader(HEADER);
        if (key == null || key.isBlank()) {
            if (required) {
                problems.write(response, HttpStatus.BAD_REQUEST, "CLAVE_IDEMPOTENCIA_REQUERIDA",
                        "Falta la cabecera Idempotency-Key en esta operación.");
            } else {
                chain.doFilter(request, response);
            }
            return;
        }
        if (!VALID_KEY.matcher(key).matches()) {
            problems.write(response, HttpStatus.BAD_REQUEST, "CLAVE_IDEMPOTENCIA_INVALIDA",
                    "La Idempotency-Key debe tener entre 8 y 100 caracteres (letras, números, guion, punto o dos puntos).");
            return;
        }
        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            problems.write(response, HttpStatus.CONTENT_TOO_LARGE, "CUERPO_DEMASIADO_GRANDE",
                    "La solicitud es demasiado grande.");
            return;
        }

        String scope = auth.getName() + "|" + key;
        Begin begin = store.begin(scope, fingerprint(request, body));
        switch (begin) {
            case Begin.Replay replay -> replay(response, replay.response());
            case Begin.InProgress ignored -> problems.write(response, HttpStatus.CONFLICT, "OPERACION_EN_CURSO",
                    "Ya estamos procesando esa operación. Espera un momento y revisa tus movimientos.");
            case Begin.Mismatch ignored -> problems.write(response, HttpStatus.UNPROCESSABLE_ENTITY,
                    "CLAVE_IDEMPOTENCIA_REUTILIZADA", "Esa clave ya se usó con otra solicitud. Genera una clave nueva.");
            case Begin.Started ignored -> execute(new CachedBodyRequest(request, body), response, chain, scope);
        }
    }

    private void execute(HttpServletRequest request, HttpServletResponse response, FilterChain chain, String scope)
            throws IOException, ServletException {
        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(request, wrapper);
        } catch (IOException | ServletException | RuntimeException e) {
            store.release(scope);
            throw e;
        }
        int status = wrapper.getStatus();
        if (status >= 200 && status < 300) {
            store.complete(scope, new StoredResponse(status, wrapper.getContentType(),
                    new String(wrapper.getContentAsByteArray(), StandardCharsets.UTF_8)));
        } else {
            store.release(scope); // un error no se recuerda: el cliente puede corregir y reintentar con la misma clave
        }
        wrapper.copyBodyToResponse();
    }

    private static void replay(HttpServletResponse response, StoredResponse stored) throws IOException {
        response.setStatus(stored.status());
        if (stored.contentType() != null) {
            response.setContentType(stored.contentType());
        }
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(REPLAYED_HEADER, "true");
        response.getWriter().write(stored.body());
    }

    private static String fingerprint(HttpServletRequest request, byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((request.getMethod() + "\n" + request.getRequestURI() + "\n"
                    + request.getQueryString() + "\n").getBytes(StandardCharsets.UTF_8));
            digest.update(body);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    /** Devuelve el cuerpo ya leído, para que el controlador pueda leerlo de nuevo. */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream source = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return source.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("Lectura asíncrona no soportada");
                }

                @Override
                public int read() {
                    return source.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            String encoding = getCharacterEncoding() == null ? StandardCharsets.UTF_8.name() : getCharacterEncoding();
            return new BufferedReader(new InputStreamReader(getInputStream(), java.nio.charset.Charset.forName(encoding)));
        }
    }
}
