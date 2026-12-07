package com.galileobank.shared.config;

import com.galileobank.shared.domain.ActiveSessionChecker;
import io.micrometer.tracing.Tracer;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Protege la API: toda ruta exige un JWT válido salvo las de {@link PublicPaths}.
 *
 * <ul>
 *   <li><b>Sin sesión en el servidor</b> (stateless): cada petición trae su token; no hay cookies.</li>
 *   <li><b>CSRF activo</b>, con exenciones mínimas: ese ataque aprovecha cookies que el navegador envía solo,
 *       y aquí la credencial va en la cabecera {@code Authorization}, que el navegador no añade por su cuenta;
 *       por eso se exime a las peticiones con token Bearer y a las rutas públicas, y nada más. Una petición
 *       sin token a una ruta protegida recibe 403 (falta el token anti-CSRF) en vez de 401.</li>
 *   <li><b>CORS</b> solo para los orígenes configurados (la app Ionic).</li>
 *   <li>Spring Security añade además cabeceras seguras por defecto ({@code X-Content-Type-Options},
 *       {@code Cache-Control: no-store}, etc.).</li>
 * </ul>
 */
@Configuration
@EnableConfigurationProperties(CorsProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, JwtDecoder jwtDecoder, ActiveSessionChecker sessions, CorsConfigurationSource cors,
            ObjectProvider<Tracer> tracer)
            throws Exception {
        ProblemSecurityHandlers problemHandlers = new ProblemSecurityHandlers(tracer);
        http
                // CSRF sigue activo. Se exime solo donde no puede haber ataque: las rutas públicas (no hay sesión
                // que suplantar) y las peticiones con token Bearer (el servidor de recursos las exime solo).
                .csrf(csrf -> csrf.ignoringRequestMatchers(PublicPaths.PATTERNS))
                .cors(c -> c.configurationSource(cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(PublicPaths.PATTERNS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.decoder(new SessionBoundJwtDecoder(jwtDecoder, sessions)))
                        .authenticationEntryPoint(problemHandlers)
                        .accessDeniedHandler(problemHandlers))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(problemHandlers)
                        .accessDeniedHandler(problemHandlers));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.allowedOrigins());
        config.setAllowedMethods(List.of(
                HttpMethod.GET.name(), HttpMethod.POST.name(), HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(), HttpMethod.DELETE.name(), HttpMethod.OPTIONS.name()));
        config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "Idempotency-Key"));
        config.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER));
        config.setMaxAge(3600L); // el navegador puede recordar el permiso 1 h y evitar un preflight por petición
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
