package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

/** Prueba unitaria pura (sin Spring): verifica lo que la documentación promete al front. */
class OpenApiConfigTest {

    private final OpenAPI openApi = new OpenApiConfig().galileoOpenApi();

    @Test
    void describeLaApiConSuTituloYVersion() {
        assertThat(openApi.getInfo().getTitle()).isEqualTo("Galileo BANK API");
        assertThat(openApi.getInfo().getVersion()).isEqualTo("v1");
    }

    @Test
    void declaraElEsquemaBearerJwt() {
        SecurityScheme scheme = openApi.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_AUTH);

        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(scheme.getScheme()).isEqualTo("bearer");
        assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
    }
}
