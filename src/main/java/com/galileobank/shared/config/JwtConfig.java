package com.galileobank.shared.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Clave de firma y codificador/decodificador de JWT, compartidos por todos los módulos:
 * un módulo emite tokens y todos los demás los validan con la misma clave.
 *
 * <p>La clave se firma con HMAC-SHA256 (simétrica): sirve mientras emisor y validadores sean el
 * mismo proceso. Si se separa en microservicios, se cambia a clave asimétrica (RS256) sin tocar
 * los casos de uso, porque solo este archivo conoce el algoritmo.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);
    /** HS256 exige una clave de al menos 256 bits. */
    static final int MIN_KEY_BYTES = 32;

    @Bean
    public SecretKey jwtSigningKey(JwtProperties properties) {
        byte[] bytes;
        if (properties.secret() == null || properties.secret().isBlank()) {
            log.warn("JWT_SECRET no está configurado: se usa una clave aleatoria solo para esta ejecución. "
                    + "Los tokens dejarán de valer al reiniciar. En producción debe venir del gestor de secretos.");
            bytes = new byte[MIN_KEY_BYTES];
            new SecureRandom().nextBytes(bytes);
        } else {
            try {
                bytes = Base64.getDecoder().decode(properties.secret().trim());
            } catch (IllegalArgumentException e) {
                // No se incluye el valor en el mensaje: es un secreto.
                throw new IllegalStateException("galileo.security.jwt.secret debe estar codificada en Base64.");
            }
            if (bytes.length < MIN_KEY_BYTES) {
                throw new IllegalStateException(
                        "galileo.security.jwt.secret debe tener al menos 32 bytes (256 bits) en Base64.");
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
