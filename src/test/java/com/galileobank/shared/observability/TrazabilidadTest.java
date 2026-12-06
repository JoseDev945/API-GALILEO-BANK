package com.galileobank.shared.observability;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.tracing.Tracer;
import io.opentelemetry.api.OpenTelemetry;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * Verifica que la observabilidad está realmente cableada: existen los componentes de
 * OpenTelemetry, el servicio se identifica correctamente y cada petición queda dentro de
 * una traza que continúa la que envía el cliente (estándar W3C {@code traceparent}).
 *
 * <p>Se usa un servidor HTTP real (puerto aleatorio) y no MockMvc, porque la propagación
 * de la traza ocurre en los filtros del servidor y queremos probar el recorrido completo.
 *
 * <p>{@code @SpringBootTest} apaga el sistema de trazas por defecto (y con él la propagación
 * del {@code traceparent}); {@code @AutoConfigureTracing} lo vuelve a encender como en
 * ejecución real. El exportador OTLP se desactiva porque en pruebas no hay collector al
 * que enviar datos.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.tracing.export.otlp.enabled=false")
@AutoConfigureTracing
@Import(TrazabilidadTest.EndpointDeSonda.class)
class TrazabilidadTest {

    /** Trace-id de ejemplo en formato W3C: 32 hex. */
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String TRACEPARENT = "00-" + TRACE_ID + "-00f067aa0ba902b7-01";

    @LocalServerPort
    private int port;

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private Tracer tracer;

    @Autowired
    private Environment environment;

    /** Endpoint solo para pruebas (bajo una ruta pública, así no exige token): devuelve el trace-id que ve el código durante la petición. */
    @RestController
    static class EndpointDeSonda {
        @GetMapping("/api/v1/ayuda/sonda")
        String sonda() {
            return MDC.get("traceId");
        }
    }

    @Test
    void openTelemetryYElTrazadorEstanDisponibles() {
        assertThat(openTelemetry).isNotNull();
        assertThat(tracer).isNotNull();
    }

    @Test
    void elServicioSeIdentificaConSuNombreYNamespace() {
        assertThat(environment.getProperty("management.opentelemetry.resource-attributes.service.name"))
                .isEqualTo("galileo-bank-api");
        assertThat(environment.getProperty("management.opentelemetry.resource-attributes.service.namespace"))
                .isEqualTo("galileo-bank");
    }

    @Test
    void laPeticionContinuaLaTrazaQueEnviaElCliente() {
        // Si el front o un gateway ya abrió una traza, la API debe unirse a ella (mismo trace-id)
        // para que se vea el recorrido completo de punta a punta.
        String traceId = cliente().get().uri("/api/v1/ayuda/sonda").header("traceparent", TRACEPARENT)
                .retrieve().body(String.class);

        assertThat(traceId).isEqualTo(TRACE_ID);
    }

    @Test
    void sinTraceparentLaApiAbreUnaTrazaNueva() {
        String traceId = cliente().get().uri("/api/v1/ayuda/sonda").retrieve().body(String.class);

        assertThat(traceId).matches("[0-9a-f]{32}").isNotEqualTo(TRACE_ID);
    }

    private RestClient cliente() {
        return RestClient.create("http://localhost:" + port);
    }
}
