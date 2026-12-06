package com.galileobank.shared.secrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class InfisicalSettingsTest {

    private static MockEnvironment entornoCompleto() {
        return new MockEnvironment()
                .withProperty("infisical.enabled", "true")
                .withProperty("infisical.client-id", "id-123")
                .withProperty("infisical.client-secret", "super-secreto")
                .withProperty("infisical.project-id", "proyecto-1")
                .withProperty("infisical.environment", "prod");
    }

    @Test
    void sinConfiguracionQuedaApagadoYConValoresPorDefecto() {
        InfisicalSettings s = InfisicalSettings.from(new MockEnvironment());

        assertThat(s.enabled()).isFalse();
        assertThat(s.url()).isEqualTo("https://us.infisical.com");
        assertThat(s.secretPath()).isEqualTo("/");
    }

    @Test
    void leeLasPropiedadesYQuitaLaBarraFinalDeLaUrl() {
        InfisicalSettings s = InfisicalSettings.from(
                entornoCompleto().withProperty("infisical.url", "https://eu.infisical.com/"));

        assertThat(s.enabled()).isTrue();
        assertThat(s.url()).isEqualTo("https://eu.infisical.com");
        assertThat(s.clientId()).isEqualTo("id-123");
        assertThat(s.projectId()).isEqualTo("proyecto-1");
        assertThat(s.environment()).isEqualTo("prod");
    }

    @Test
    void laConfiguracionCompletaEsValida() {
        assertThatCode(() -> InfisicalSettings.from(entornoCompleto()).validate()).doesNotThrowAnyException();
    }

    @Test
    void siFaltanVariablesElErrorLasNombraTodas() {
        InfisicalSettings s = InfisicalSettings.from(new MockEnvironment().withProperty("infisical.enabled", "true"));

        assertThatThrownBy(s::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INFISICAL_CLIENT_ID")
                .hasMessageContaining("INFISICAL_CLIENT_SECRET")
                .hasMessageContaining("INFISICAL_PROJECT_ID")
                .hasMessageContaining("INFISICAL_ENVIRONMENT");
    }

    @Test
    void rechazaHttpFueraDeLocalhostPorqueViajanCredenciales() {
        InfisicalSettings s = InfisicalSettings.from(
                entornoCompleto().withProperty("infisical.url", "http://infisical.midominio.com"));

        assertThatThrownBy(s::validate).hasMessageContaining("https");
    }

    @Test
    void aceptaHttpSoloEnLocalhost() {
        InfisicalSettings s = InfisicalSettings.from(
                entornoCompleto().withProperty("infisical.url", "http://localhost:8080"));

        assertThatCode(s::validate).doesNotThrowAnyException();
    }

    @Test
    void rechazaUnaUrlMalFormada() {
        InfisicalSettings s = InfisicalSettings.from(
                entornoCompleto().withProperty("infisical.url", "http://no valida"));

        assertThatThrownBy(s::validate).hasMessageContaining("INFISICAL_URL");
    }

    @Test
    void toStringNoExponeLasCredenciales() {
        String texto = InfisicalSettings.from(entornoCompleto()).toString();

        assertThat(texto).doesNotContain("super-secreto").doesNotContain("id-123");
    }
}
