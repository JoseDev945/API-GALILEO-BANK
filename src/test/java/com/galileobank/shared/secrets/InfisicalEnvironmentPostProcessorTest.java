package com.galileobank.shared.secrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.logging.DeferredLogs;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class InfisicalEnvironmentPostProcessorTest {

    private final InfisicalEnvironmentPostProcessor postProcessor =
            new InfisicalEnvironmentPostProcessor(new DeferredLogs());

    /** Entorno de Spring con las variables INFISICAL_* y, opcionalmente, variables de entorno reales. */
    private static StandardEnvironment entorno(String url, Map<String, Object> variablesDeEntorno) {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                new SystemEnvironmentPropertySource(
                        StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, variablesDeEntorno));
        env.getPropertySources().addFirst(new MapPropertySource("prueba", Map.of(
                "infisical.enabled", "true",
                "infisical.url", url,
                "infisical.client-id", "id-123",
                "infisical.client-secret", "super-secreto",
                "infisical.project-id", "proyecto-1",
                "infisical.environment", "prod")));
        return env;
    }

    @Test
    void apagadoNoHaceNingunaLlamadaNiAgregaFuentes() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            StandardEnvironment env = new StandardEnvironment();

            postProcessor.postProcessEnvironment(env, null);

            assertThat(env.getPropertySources().contains(InfisicalEnvironmentPostProcessor.NOMBRE_FUENTE)).isFalse();
            assertThat(infisical.llamadas.get()).isZero();
        }
    }

    @Test
    void losSecretosQuedanDisponiblesComoSiFueranVariablesDeEntorno() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            StandardEnvironment env = entorno(infisical.url(), Map.of());

            postProcessor.postProcessEnvironment(env, null);

            assertThat(env.getProperty("JWT_SECRET")).isEqualTo("valor-jwt");
            // Misma regla de las variables de entorno: SPRING_MAIL_HOST llena spring.mail.host.
            assertThat(env.getProperty("spring.mail.host")).isEqualTo("smtp.ejemplo.com");
        }
    }

    @Test
    void unaVariableDeEntornoRealGanaSobreInfisical() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            StandardEnvironment env = entorno(infisical.url(), Map.of("JWT_SECRET", "desde-el-entorno"));

            postProcessor.postProcessEnvironment(env, null);

            assertThat(env.getProperty("JWT_SECRET")).isEqualTo("desde-el-entorno");
            assertThat(env.getProperty("spring.mail.host")).isEqualTo("smtp.ejemplo.com");
        }
    }

    @Test
    void sinFuenteDeVariablesDeEntornoLaAgregaAlFinal() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            StandardEnvironment env = entorno(infisical.url(), Map.of());
            env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);

            postProcessor.postProcessEnvironment(env, null);

            assertThat(env.getProperty("JWT_SECRET")).isEqualTo("valor-jwt");
        }
    }

    @Test
    void siInfisicalFallaLaAplicacionNoArranca() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer()) {
            infisical.loginResponde(401, "{}");
            StandardEnvironment env = entorno(infisical.url(), Map.of());

            assertThatThrownBy(() -> postProcessor.postProcessEnvironment(env, null))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("HTTP 401");
        }
    }

    @Test
    void estaRegistradoEnSpringFactoriesYSeEjecutaAlArrancarLaAplicacion() throws IOException {
        try (FakeInfisicalServer infisical = new FakeInfisicalServer();
                ConfigurableApplicationContext contexto = new SpringApplicationBuilder(ConfigMinima.class)
                        .web(WebApplicationType.NONE)
                        .properties(
                                "infisical.enabled=true",
                                "infisical.url=" + infisical.url(),
                                "infisical.client-id=id-123",
                                "infisical.client-secret=super-secreto",
                                "infisical.project-id=proyecto-1",
                                "infisical.environment=prod")
                        .run()) {
            assertThat(contexto.getEnvironment().getProperty("JWT_SECRET")).isEqualTo("valor-jwt");
        }
    }

    @Configuration
    static class ConfigMinima {
    }

    @Test
    void siFaltaConfiguracionFallaAntesDeLlamarALaRed() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("prueba", Map.of("infisical.enabled", "true")));

        assertThatThrownBy(() -> postProcessor.postProcessEnvironment(env, null))
                .hasMessageContaining("INFISICAL_CLIENT_ID");
    }
}
