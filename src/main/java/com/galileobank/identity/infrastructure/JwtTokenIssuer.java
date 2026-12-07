package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.AccessToken;
import com.galileobank.identity.application.TokenIssuer;
import com.galileobank.identity.domain.User;
import com.galileobank.shared.config.JwtProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/**
 * Emite el token de acceso como JWT firmado con HMAC-SHA256.
 *
 * <p>El token lleva solo lo imprescindible: quién es ({@code sub} = id de la cuenta, no el nombre
 * de usuario ni datos personales), quién lo emitió, cuándo vence y a qué sesión pertenece ({@code sid}, un id
 * opaco que permite cerrar esa sesión). Los datos del cliente se piden a la API; así un token filtrado no expone
 * información personal.
 */
class JwtTokenIssuer implements TokenIssuer {

    /** Nombre del claim con el id de la sesión. */
    static final String SESSION_CLAIM = "sid";

    private final JwtEncoder encoder;
    private final Clock clock;
    private final JwtProperties properties;

    JwtTokenIssuer(JwtEncoder encoder, Clock clock, JwtProperties properties) {
        this.encoder = encoder;
        this.clock = clock;
        this.properties = properties;
    }

    @Override
    public AccessToken issue(User user, UUID sessionId) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.id().toString())
                .claim(SESSION_CLAIM, sessionId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, properties.accessTtl().toSeconds());
    }
}
