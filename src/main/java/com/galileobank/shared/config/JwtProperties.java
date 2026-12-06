package com.galileobank.shared.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades {@code galileo.security.jwt.*}.
 *
 * @param secret    clave de firma en Base64 (mínimo 32 bytes). Llega por la variable de entorno
 *                  {@code JWT_SECRET} desde el gestor de secretos; nunca se escribe en el repositorio.
 *                  Si falta, en desarrollo se genera una al arrancar (los tokens mueren al reiniciar);
 *                  el perfil prod la exige.
 * @param accessTtl vida del token de acceso
 * @param issuer    quién emite el token (claim {@code iss})
 */
@ConfigurationProperties("galileo.security.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("1h") Duration accessTtl,
        @DefaultValue("galileo-bank-api") String issuer) {

    @Override
    public String toString() {
        return "JwtProperties[accessTtl=" + accessTtl + ", issuer=" + issuer + "]"; // sin la clave
    }
}
