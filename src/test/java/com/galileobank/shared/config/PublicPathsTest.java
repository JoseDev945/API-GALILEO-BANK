package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PublicPathsTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/v1/auth/login", "/api/v1/auth/registro", "/api/v1/ayuda/faqs", "/api/v1/ubicaciones",
        "/actuator/health", "/actuator/health/liveness", "/v3/api-docs", "/v3/api-docs/swagger-config",
        "/swagger-ui/index.html", "/swagger-ui.html"})
    void lasRutasPublicasNoExigenToken(String path) {
        assertThat(PublicPaths.matches(path)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/v1/cuentas", "/api/v1/transferencias", "/api/v1/perfil", "/actuator/env", "/actuator/heapdump",
        "/api/v1/authx", "/api/v1/auth-admin/usuarios", "/"})
    void todoLoDemasExigeToken(String path) {
        assertThat(PublicPaths.matches(path)).isFalse();
    }

    @Test
    void laDocumentacionMarcaConCandadoSoloLosEndpointsProtegidos() {
        PathItem publico = new PathItem().get(new Operation());
        PathItem protegido = new PathItem().get(new Operation()).post(new Operation());
        OpenAPI openApi = new OpenAPI().paths(new Paths()
                .addPathItem("/api/v1/auth/login", publico)
                .addPathItem("/api/v1/cuentas", protegido));

        OpenApiConfig.requireBearerOnProtectedPaths(openApi);

        assertThat(publico.getGet().getSecurity()).isNull();
        assertThat(protegido.getGet().getSecurity()).hasSize(1);
        assertThat(protegido.getPost().getSecurity().get(0)).containsKey(OpenApiConfig.BEARER_AUTH);
    }

    @Test
    void unContratoSinRutasNoFalla() {
        OpenApiConfig.requireBearerOnProtectedPaths(new OpenAPI());
    }
}
