package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.shared.domain.IdempotencyStore;
import com.galileobank.shared.domain.IdempotencyStore.Begin;
import com.galileobank.shared.domain.IdempotencyStore.StoredResponse;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class IdempotencyFilterTest {

    private static final String CLAVE = "3f2b8c1e-aaaa-bbbb-cccc-0123456789ab";
    private static final String CUERPO = "{\"monto\":10}";

    @SuppressWarnings("unchecked")
    private final ObjectProvider<Tracer> tracer = mock(ObjectProvider.class);
    private final IdempotencyStore store = mock(IdempotencyStore.class);
    private final IdempotencyFilter filter = new IdempotencyFilter(store, new ProblemJsonWriter(tracer), false);
    private final IdempotencyFilter exigente = new IdempotencyFilter(store, new ProblemJsonWriter(tracer), true);

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static void sesionDe(String cliente) {
        var auth = new TestingAuthenticationToken(cliente, "n/a");
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private static MockHttpServletRequest post(String ruta, String clave, String cuerpo) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", ruta);
        request.setRequestURI(ruta);
        request.setContent(cuerpo.getBytes(StandardCharsets.UTF_8));
        if (clave != null) {
            request.addHeader("Idempotency-Key", clave);
        }
        return request;
    }

    /** Cadena que simula al controlador: responde con el estado y cuerpo dados y cuenta cuántas veces corrió. */
    private static FilterChain controlador(int estado, String cuerpo, AtomicReference<String> cuerpoLeido, int[] veces) {
        return (req, res) -> {
            veces[0]++;
            if (cuerpoLeido != null) {
                cuerpoLeido.set(new String(req.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            }
            HttpServletResponse http = (HttpServletResponse) res;
            http.setStatus(estado);
            http.setContentType("application/json");
            http.getWriter().write(cuerpo);
        };
    }

    @Test
    void laPrimeraVezEjecutaLaOperacionGuardaLaRespuestaYElControladorSigueLeyendoElCuerpo() throws Exception {
        sesionDe("ana");
        when(store.begin(eq("ana|" + CLAVE), any())).thenReturn(new Begin.Started());
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> leido = new AtomicReference<>();
        int[] veces = {0};

        filter.doFilter(post("/api/v1/transferencias", CLAVE, CUERPO), response,
                controlador(201, "{\"id\":\"t1\"}", leido, veces));

        assertThat(veces[0]).isEqualTo(1);
        assertThat(leido.get()).isEqualTo(CUERPO);
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).isEqualTo("{\"id\":\"t1\"}");
        verify(store).complete("ana|" + CLAVE, new StoredResponse(201, "application/json", "{\"id\":\"t1\"}"));
    }

    @Test
    void unReintentoRepiteLaRespuestaGuardadaSinEjecutarNada() throws Exception {
        sesionDe("ana");
        when(store.begin(eq("ana|" + CLAVE), any()))
                .thenReturn(new Begin.Replay(new StoredResponse(201, "application/json", "{\"id\":\"t1\"}")));
        MockHttpServletResponse response = new MockHttpServletResponse();
        int[] veces = {0};

        filter.doFilter(post("/api/v1/transferencias", CLAVE, CUERPO), response, controlador(500, "no", null, veces));

        assertThat(veces[0]).isZero();
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).isEqualTo("{\"id\":\"t1\"}");
        assertThat(response.getHeader("Idempotency-Replayed")).isEqualTo("true");
    }

    @Test
    void conLaMismaClaveYOtraSolicitudResponde422() throws Exception {
        sesionDe("ana");
        when(store.begin(any(), any())).thenReturn(new Begin.Mismatch());
        MockHttpServletResponse response = new MockHttpServletResponse();
        int[] veces = {0};

        filter.doFilter(post("/api/v1/transferencias", CLAVE, CUERPO), response, controlador(201, "x", null, veces));

        assertThat(veces[0]).isZero();
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(response.getContentAsString()).contains("\"code\":\"CLAVE_IDEMPOTENCIA_REUTILIZADA\"");
        assertThat(response.getContentType()).startsWith("application/problem+json");
    }

    @Test
    void siLaPrimeraAunSeProcesaResponde409() throws Exception {
        sesionDe("ana");
        when(store.begin(any(), any())).thenReturn(new Begin.InProgress());
        MockHttpServletResponse response = new MockHttpServletResponse();
        int[] veces = {0};

        filter.doFilter(post("/api/v1/pagos/programados/abc/pagar", CLAVE, "{}"), response,
                controlador(200, "x", null, veces));

        assertThat(veces[0]).isZero();
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString()).contains("\"code\":\"OPERACION_EN_CURSO\"");
    }

    @Test
    void unaRespuestaDeErrorNoSeRecuerdaYLiberaLaClave() throws Exception {
        sesionDe("ana");
        when(store.begin(any(), any())).thenReturn(new Begin.Started());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post("/api/v1/transferencias", CLAVE, CUERPO), response,
                controlador(422, "{\"code\":\"SALDO_INSUFICIENTE\"}", null, new int[1]));

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(response.getContentAsString()).contains("SALDO_INSUFICIENTE"); // el cliente sí ve el error
        verify(store).release("ana|" + CLAVE);
        verify(store, never()).complete(any(), any());
    }

    @Test
    void siLaOperacionLanzaUnaExcepcionLiberaLaClaveYLaPropaga() {
        sesionDe("ana");
        when(store.begin(any(), any())).thenReturn(new Begin.Started());
        FilterChain falla = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> filter.doFilter(
                        post("/api/v1/transferencias", CLAVE, CUERPO), new MockHttpServletResponse(), falla))
                .isInstanceOf(IllegalStateException.class);
        verify(store).release("ana|" + CLAVE);
    }

    @Test
    void laClaveSeGuardaPorClienteYLaHuellaCambiaConElCuerpo() throws Exception {
        when(store.begin(any(), any())).thenReturn(new Begin.Started());
        var huellas = org.mockito.ArgumentCaptor.forClass(String.class);

        sesionDe("ana");
        filter.doFilter(post("/api/v1/transferencias", CLAVE, "{\"monto\":10}"), new MockHttpServletResponse(),
                controlador(201, "x", null, new int[1]));
        sesionDe("luis");
        filter.doFilter(post("/api/v1/transferencias", CLAVE, "{\"monto\":99}"), new MockHttpServletResponse(),
                controlador(201, "x", null, new int[1]));

        var ambitos = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(store, org.mockito.Mockito.times(2)).begin(ambitos.capture(), huellas.capture());
        assertThat(ambitos.getAllValues()).containsExactly("ana|" + CLAVE, "luis|" + CLAVE);
        assertThat(huellas.getAllValues().get(0)).isNotEqualTo(huellas.getAllValues().get(1)).hasSize(64);
    }

    @Test
    void sinLaCabeceraLaOperacionSigueComoAntesSalvoQueSeExija() throws Exception {
        sesionDe("ana");
        int[] veces = {0};
        MockHttpServletResponse libre = new MockHttpServletResponse();
        filter.doFilter(post("/api/v1/transferencias", null, CUERPO), libre, controlador(201, "x", null, veces));
        assertThat(veces[0]).isEqualTo(1);
        assertThat(libre.getStatus()).isEqualTo(201);

        MockHttpServletResponse estricta = new MockHttpServletResponse();
        exigente.doFilter(post("/api/v1/transferencias", null, CUERPO), estricta, controlador(201, "x", null, veces));
        assertThat(veces[0]).isEqualTo(1); // no volvió a ejecutar
        assertThat(estricta.getStatus()).isEqualTo(400);
        assertThat(estricta.getContentAsString()).contains("\"code\":\"CLAVE_IDEMPOTENCIA_REQUERIDA\"");
        verifyNoInteractions(store);
    }

    @Test
    void unaClaveMalFormadaSeRechaza() throws Exception {
        sesionDe("ana");
        for (String mala : new String[] {"corta", "con espacios en medio", "x".repeat(101), "inyeccion\"}", "ñandú-ñandú"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            int[] veces = {0};

            filter.doFilter(post("/api/v1/transferencias", mala, CUERPO), response, controlador(201, "x", null, veces));

            assertThat(response.getStatus()).as(mala).isEqualTo(400);
            assertThat(response.getContentAsString()).contains("\"code\":\"CLAVE_IDEMPOTENCIA_INVALIDA\"");
            assertThat(veces[0]).isZero();
        }
        verifyNoInteractions(store);
    }

    @Test
    void unCuerpoEnormeSeRechazaConUn413() throws Exception {
        sesionDe("ana");
        MockHttpServletResponse response = new MockHttpServletResponse();
        int[] veces = {0};

        filter.doFilter(post("/api/v1/transferencias", CLAVE, "x".repeat(16 * 1024 + 1)), response,
                controlador(201, "x", null, veces));

        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(veces[0]).isZero();
        verifyNoInteractions(store);
    }

    @Test
    void sinSesionNoHaceNadaYLaSeguridadResponde401() throws Exception {
        int[] veces = {0};

        filter.doFilter(post("/api/v1/transferencias", CLAVE, CUERPO), new MockHttpServletResponse(),
                controlador(401, "x", null, veces));

        assertThat(veces[0]).isEqualTo(1); // pasa tal cual; no guarda ni consulta nada
        verifyNoInteractions(store);
    }

    @Test
    void soloAplicaAlosPostDeDineroYNoAOtrasRutasNiMetodos() throws Exception {
        sesionDe("ana");
        int[] veces = {0};
        for (MockHttpServletRequest request : new MockHttpServletRequest[] {
                post("/api/v1/perfil/contacto", CLAVE, CUERPO),
                post("/api/v1/pagos/programados/abc", CLAVE, CUERPO),
                post("/api/v1/transferencias/comisiones", CLAVE, CUERPO)}) {
            filter.doFilter(request, new MockHttpServletResponse(), controlador(200, "x", null, veces));
        }
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/v1/transferencias");
        get.setRequestURI("/api/v1/transferencias");
        get.addHeader("Idempotency-Key", CLAVE);
        filter.doFilter(get, new MockHttpServletResponse(), controlador(200, "x", null, veces));

        assertThat(veces[0]).isEqualTo(4);
        verifyNoInteractions(store);
    }
}
