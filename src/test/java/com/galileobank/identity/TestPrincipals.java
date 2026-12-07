package com.galileobank.identity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Principal de prueba equivalente al que Spring arma con un token real: {@code sub} = cliente y {@code sid} = sesión. */
public final class TestPrincipals {

    private TestPrincipals() {
    }

    public static JwtAuthenticationToken of(UUID userId, UUID sessionId) {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("token-de-prueba").header("alg", "HS256")
                .subject(userId.toString()).claim("sid", sessionId.toString())
                .issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        return new JwtAuthenticationToken(jwt, List.of());
    }
}
