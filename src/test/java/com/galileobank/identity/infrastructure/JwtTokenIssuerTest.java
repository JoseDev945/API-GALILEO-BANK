package com.galileobank.identity.infrastructure;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.identity.application.AccessToken;
import com.galileobank.identity.domain.User;
import com.galileobank.shared.config.JwtConfig;
import com.galileobank.shared.config.JwtProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** Se prueba con el codificador y decodificador reales: lo que se firma debe poder validarse. */
class JwtTokenIssuerTest {

    private static final UUID SESSION = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private final JwtProperties properties = new JwtProperties(SECRET, Duration.ofMinutes(30), "galileo-test");
    private final JwtConfig config = new JwtConfig();
    private final SecretKey key = config.jwtSigningKey(properties);

    @Test
    void emiteUnJwtValidoConElIdDeLaCuentaComoSujetoYLaVigenciaConfigurada() {
        // El reloj va a la fecha actual real: el decodificador valida el vencimiento contra la hora del sistema.
        Clock reloj = Clock.systemUTC();
        JwtTokenIssuer issuer = new JwtTokenIssuer(config.jwtEncoder(key), reloj, properties);
        User user = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW).activate();

        AccessToken token = issuer.issue(user, SESSION);

        Jwt jwt = config.jwtDecoder(key).decode(token.value());
        assertThat(jwt.getSubject()).isEqualTo(user.id().toString());
        assertThat(jwt.getClaimAsString("sid")).isEqualTo(SESSION.toString()); // id opaco de la sesión, sin datos personales
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("galileo-test");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(30));
        assertThat(token.expiresInSeconds()).isEqualTo(1800);
        // No lleva datos personales: solo se identifica con el id.
        assertThat(jwt.getClaims()).doesNotContainKeys("username", "email", "correo", "name");
    }

    @Test
    void unTokenVencidoEsRechazadoPorElDecodificador() {
        Clock reloj = Clock.fixed(NOW.minus(Duration.ofDays(2)), ZoneOffset.UTC);
        JwtTokenIssuer issuer = new JwtTokenIssuer(config.jwtEncoder(key), reloj, properties);
        User user = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW).activate();

        String viejo = issuer.issue(user, SESSION).value();

        JwtDecoder decoder = config.jwtDecoder(key);
        assertThatThrownBy(() -> decoder.decode(viejo)).isInstanceOf(JwtException.class);
    }

    @Test
    void unTokenFirmadoConOtraClaveEsRechazado() {
        JwtProperties otra = new JwtProperties(
                Base64.getEncoder().encodeToString("ZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZ".getBytes()),
                Duration.ofMinutes(30), "galileo-test");
        JwtTokenIssuer issuer = new JwtTokenIssuer(config.jwtEncoder(config.jwtSigningKey(otra)),
                Clock.systemUTC(), otra);
        User user = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW).activate();

        String falso = issuer.issue(user, SESSION).value();

        JwtDecoder decoder = config.jwtDecoder(key);
        assertThatThrownBy(() -> decoder.decode(falso)).isInstanceOf(JwtException.class);
    }
}
