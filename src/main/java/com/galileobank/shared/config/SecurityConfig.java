package com.galileobank.shared.config;

import com.galileobank.shared.domain.ActiveSessionChecker;
import io.micrometer.tracing.Tracer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Protege la API: toda ruta exige un JWT válido salvo las de {@link PublicPaths}.
 *
 * <ul>
 *   <li><b>Sin sesión en el servidor</b> (stateless): cada petición trae su token; no hay cookies.</li>
 *   <li><b>CSRF activo</b>, con exenciones mínimas: ese ataque aprovecha cookies que el navegador envía solo,
 *       y aquí la credencial va en la cabecera {@code Authorization}, que el navegador no añade por su cuenta;
 *       por eso se exime a las peticiones con token Bearer y a las rutas públicas, y nada más. Una petición
 *       sin token a una ruta protegida recibe 403 (falta el token anti-CSRF) en vez de 401.</li>
 *   <li><b>Sin CORS</b>: lo resuelve el API Gateway (Kong). La API nunca responde cabeceras
 *       {@code Access-Control-*}, así que ningún navegador puede consumirla directamente.</li>
 *   <li>Spring Security añade además cabeceras seguras por defecto ({@code X-Content-Type-Options},
 *       {@code Cache-Control: no-store}, etc.).</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, JwtDecoder jwtDecoder, ActiveSessionChecker sessions, ObjectProvider<Tracer> tracer)
            throws Exception {
        ProblemSecurityHandlers problemHandlers = new ProblemSecurityHandlers(tracer);
        http
                // CSRF sigue activo. Se exime solo donde no puede haber ataque: las rutas públicas (no hay sesión
                // que suplantar) y las peticiones con token Bearer (el servidor de recursos las exime solo).
                .csrf(csrf -> csrf.ignoringRequestMatchers(PublicPaths.PATTERNS))
                // Sin CORS a propósito: el API Gateway (Kong) es quien lo gestiona. Si el backend también lo
                // respondiera, habría cabeceras duplicadas y, peor, un navegador podría usar la API directamente
                // saltándose el gateway. Sin cabeceras Access-Control-*, el navegador bloquea esa lectura.
                .cors(AbstractHttpConfigurer::disable)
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

}
