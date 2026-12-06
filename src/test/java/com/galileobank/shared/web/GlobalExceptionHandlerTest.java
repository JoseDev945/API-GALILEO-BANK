package com.galileobank.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.ConflictException;
import com.galileobank.shared.domain.NotFoundException;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Prueba unitaria del formato de errores: se monta solo el manejador con un controlador
 * falso que lanza cada tipo de error, sin levantar toda la aplicación.
 */
class GlobalExceptionHandlerTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    private MockMvc mockMvc;
    private GlobalExceptionHandler handler;

    /** Cuerpo de ejemplo con una regla de validación. */
    record Cuerpo(@NotBlank(message = "es obligatorio") String nombre) {
    }

    @RestController
    static class ControladorFalso {
        @GetMapping("/no-existe")
        String noExiste() {
            throw new NotFoundException("CUENTA_NO_ENCONTRADA", "La cuenta no existe.");
        }

        @GetMapping("/conflicto")
        String conflicto() {
            throw new ConflictException("USUARIO_DUPLICADO", "Ese usuario ya está registrado.");
        }

        @GetMapping("/regla")
        String regla() {
            throw new BusinessRuleException("SALDO_INSUFICIENTE", "No tienes saldo suficiente.");
        }

        @GetMapping("/limite")
        String limite() {
            throw new com.galileobank.shared.domain.RateLimitedException(
                    "REENVIO_MUY_PRONTO", "Espera antes de reenviar.", java.time.Duration.ofSeconds(42));
        }

        @GetMapping("/no-autenticado")
        String noAutenticado() {
            throw new com.galileobank.shared.domain.UnauthorizedException("CREDENCIALES_INVALIDAS", "No autenticado.");
        }

        @GetMapping("/prohibido")
        String prohibido() {
            throw new com.galileobank.shared.domain.ForbiddenException("CUENTA_NO_VERIFICADA", "Prohibido.");
        }

        @GetMapping("/explota")
        String explota() {
            throw new IllegalStateException("fallo interno: SELECT * FROM cuentas");
        }

        @PostMapping("/validar")
        ResponseEntity<Void> validar(@Valid @RequestBody Cuerpo cuerpo) {
            return ResponseEntity.ok().build();
        }
    }

    @BeforeEach
    void preparar() {
        // Se simula una traza activa para comprobar que su id viaja en el error.
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(context);
        when(context.traceId()).thenReturn(TRACE_ID);

        handler = new GlobalExceptionHandler(tracer);
        mockMvc = MockMvcBuilders.standaloneSetup(new ControladorFalso()).setControllerAdvice(handler).build();
    }

    @Test
    void noEncontradoDevuelve404ConCodigoYTraceId() throws Exception {
        mockMvc.perform(get("/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CUENTA_NO_ENCONTRADA"))
                .andExpect(jsonPath("$.detail").value("La cuenta no existe."))
                .andExpect(jsonPath("$.traceId").value(TRACE_ID));
    }

    @Test
    void conflictoDevuelve409() throws Exception {
        mockMvc.perform(get("/conflicto"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USUARIO_DUPLICADO"));
    }

    @Test
    void reglaDeNegocioDevuelve422() throws Exception {
        mockMvc.perform(get("/regla"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SALDO_INSUFICIENTE"));
    }

    @Test
    void limiteDeFrecuenciaDevuelve429ConRetryAfter() throws Exception {
        mockMvc.perform(get("/limite"))
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Retry-After", "42"))
                .andExpect(jsonPath("$.code").value("REENVIO_MUY_PRONTO"))
                .andExpect(jsonPath("$.retryAfterSeconds").value(42));
    }

    @Test
    void noAutenticadoDevuelve401() throws Exception {
        mockMvc.perform(get("/no-autenticado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
    }

    @Test
    void sinPermisoDevuelve403() throws Exception {
        mockMvc.perform(get("/prohibido"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CUENTA_NO_VERIFICADA"));
    }

    @Test
    void errorInesperadoDevuelve500SinFiltrarDetallesInternos() throws Exception {
        mockMvc.perform(get("/explota"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.traceId").value(TRACE_ID))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("SELECT"))));
    }

    @Test
    void validacionDelCuerpoListaCadaCampoInvalido() throws Exception {
        mockMvc.perform(post("/validar").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errors[0].field").value("nombre"))
                .andExpect(jsonPath("$.errors[0].message").value("es obligatorio"))
                .andExpect(jsonPath("$.traceId").value(TRACE_ID));
    }

    @Test
    void jsonMalFormadoDevuelve400ConElMismoFormato() throws Exception {
        mockMvc.perform(post("/validar").contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PETICION_INVALIDA"))
                .andExpect(jsonPath("$.traceId").value(TRACE_ID));
    }

    @Test
    void restriccionesDeParametrosSeTraducenA400() {
        Set<ConstraintViolation<Cuerpo>> violaciones;
        try (var fabrica = Validation.buildDefaultValidatorFactory()) {
            violaciones = fabrica.getValidator().validate(new Cuerpo(""));
        }

        var respuesta = handler.handleConstraintViolation(new ConstraintViolationException(violaciones));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(400);
        assertThat(respuesta.getBody().toString()).contains("VALIDACION_FALLIDA");
    }

    @Test
    void sinTrazaActivaElErrorSeDevuelveSinTraceId() throws Exception {
        Tracer sinTraza = mock(Tracer.class); // currentSpan() devuelve null
        MockMvc sinTrazaMvc = MockMvcBuilders.standaloneSetup(new ControladorFalso())
                .setControllerAdvice(new GlobalExceptionHandler(sinTraza)).build();

        sinTrazaMvc.perform(get("/regla"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.traceId").doesNotExist());
    }
}
