package com.galileobank.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadatos globales de la documentación OpenAPI.
 *
 * <p>Cada módulo documenta sus propios endpoints con las anotaciones de springdoc
 * ({@code @Operation}, {@code @ApiResponse}, {@code @Schema}); esta clase solo define
 * lo que es común a toda la API: título, versión y el esquema de autenticación.
 */
@Configuration
public class OpenApiConfig {

    /** Nombre del esquema de seguridad; los controladores protegidos lo referencian con {@code @SecurityRequirement}. */
    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI galileoOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Galileo BANK API")
                        .version("v1")
                        .description("API REST de la banca móvil Galileo BANK."))
                // Se declara desde ya el token JWT (Bearer) que usará el módulo de identidad,
                // para que Swagger UI muestre el botón "Authorize" desde el primer endpoint protegido.
                .components(new Components().addSecuritySchemes(BEARER_AUTH,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
