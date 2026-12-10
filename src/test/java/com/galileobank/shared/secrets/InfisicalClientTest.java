package com.galileobank.shared.secrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class InfisicalClientTest {

    private static InfisicalSettings settings(String url) {
        return new InfisicalSettings(true, url, "id-123", "super-secreto", "proyecto-1", "prod", "/");
    }

    @Test
    void autenticaConUniversalAuthYLeeLosSecretosDelAmbiente() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            Map<String, Object> secretos = new InfisicalClient(settings(infisical.url())).fetchSecrets();

            assertThat(secretos).containsEntry("JWT_SECRET", "valor-jwt")
                    .containsEntry("SPRING_MAIL_HOST", "smtp.ejemplo.com");
            assertThat(infisical.cuerpoLogin.get()).contains("\"clientId\":\"id-123\"")
                    .contains("\"clientSecret\":\"super-secreto\"");
            assertThat(infisical.autorizacionSecretos.get()).isEqualTo("Bearer token-abc");
            assertThat(infisical.consultaSecretos.get())
                    .contains("projectId=proyecto-1", "environment=prod", "secretPath=%2F", "includeImports=false");
        }
    }

    @Test
    void ignoraSecretosSinNombre() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.secretosResponde(200, "{\"secrets\":[{\"secretKey\":\"\",\"secretValue\":\"x\"}]}");
            assertThat(new InfisicalClient(settings(infisical.url())).fetchSecrets()).isEmpty();
        }
    }

    @Test
    void credencialesInvalidasFallanSinFiltrarElCuerpoDeLaRespuesta() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.loginResponde(401, "{\"message\":\"clientSecret=super-secreto invalido\"}");
            assertThatThrownBy(() -> new InfisicalClient(settings(infisical.url())).fetchSecrets())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("HTTP 401")
                    .hasMessageNotContaining("super-secreto");
        }
    }

    @Test
    void siInfisicalNiegaLaLecturaDeSecretosFallaConElCodigoHttp() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.secretosResponde(403, "{}");
            assertThatThrownBy(() -> new InfisicalClient(settings(infisical.url())).fetchSecrets())
                    .hasMessageContaining("HTTP 403")
                    .hasMessageContaining("leer los secretos");
        }
    }

    @Test
    void siElLoginNoTraeTokenFalla() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.loginResponde(200, "{}");
            assertThatThrownBy(() -> new InfisicalClient(settings(infisical.url())).fetchSecrets())
                    .hasMessageContaining("token de acceso");
        }
    }

    @Test
    void siNoHayConexionFallaSinExponerDetallesDeRed() {
        // Puerto 1: nadie escucha, la conexión es rechazada. Pausa mínima para no alargar la prueba.
        InfisicalClient cliente = new InfisicalClient(settings("http://127.0.0.1:1"), 3, Duration.ofMillis(1), m -> { });
        assertThatThrownBy(cliente::fetchSecrets)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No se pudo contactar a Infisical")
                .hasMessageContaining("tras 3 intentos");
    }

    @Test
    void siInfisicalTodaviaArrancaReintentaYAlFinalCarga() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.loginNoDisponibleLasProximas(2);
            List<String> avisos = new ArrayList<>();

            Map<String, Object> secretos = new InfisicalClient(
                            settings(infisical.url()), 5, Duration.ofMillis(1), avisos::add)
                    .fetchSecrets();

            assertThat(secretos).containsEntry("JWT_SECRET", "valor-jwt");
            assertThat(avisos).hasSize(2).allSatisfy(a -> assertThat(a)
                    .contains("aún no está listo").doesNotContain("super-secreto"));
        }
    }

    @Test
    void siInfisicalNuncaSeRecuperaSeRindeTrasLosIntentos() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.loginNoDisponibleLasProximas(100);
            InfisicalClient cliente = new InfisicalClient(settings(infisical.url()), 3, Duration.ofMillis(1), m -> { });

            assertThatThrownBy(cliente::fetchSecrets).hasMessageContaining("HTTP 503");
            assertThat(infisical.llamadas.get()).isEqualTo(3);
        }
    }

    @Test
    void lasCredencialesRechazadasNoSeReintentan() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.loginResponde(401, "{}");
            InfisicalClient cliente = new InfisicalClient(settings(infisical.url()), 5, Duration.ofMillis(1), m -> { });

            assertThatThrownBy(cliente::fetchSecrets).hasMessageContaining("HTTP 401");
            assertThat(infisical.llamadas.get()).isEqualTo(1);
        }
    }
}
