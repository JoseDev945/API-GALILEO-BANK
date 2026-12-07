package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.galileobank.shared.domain.ActiveSessionChecker;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

class SessionBoundJwtDecoderTest {

    private static final UUID USER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID SESSION = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");

    private final JwtDecoder delegate = mock(JwtDecoder.class);
    private final ActiveSessionChecker sessions = mock(ActiveSessionChecker.class);
    private final SessionBoundJwtDecoder decoder = new SessionBoundJwtDecoder(delegate, sessions);

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("t").header("alg", "HS256").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
    }

    private void decodes(Jwt jwt) {
        when(delegate.decode("t")).thenReturn(jwt);
    }

    @Test
    void conLaSesionAbiertaDevuelveElMismoToken() {
        Jwt valido = jwt().subject(USER.toString()).claim("sid", SESSION.toString()).build();
        decodes(valido);
        when(sessions.isActive(SESSION, USER)).thenReturn(true);

        assertThat(decoder.decode("t")).isSameAs(valido);
    }

    @Test
    void conLaSesionCerradaSeRechazaConMensajeGenerico() {
        decodes(jwt().subject(USER.toString()).claim("sid", SESSION.toString()).build());
        when(sessions.isActive(SESSION, USER)).thenReturn(false);

        assertThatThrownBy(() -> decoder.decode("t")).isInstanceOf(BadJwtException.class)
                .hasMessage("La sesión no está abierta");
    }

    @Test
    void sinSidOConSidOSubInvalidosSeRechaza() {
        decodes(jwt().subject(USER.toString()).build());
        assertThatThrownBy(() -> decoder.decode("t")).isInstanceOf(BadJwtException.class);

        decodes(jwt().subject(USER.toString()).claim("sid", "no-es-uuid").build());
        assertThatThrownBy(() -> decoder.decode("t")).isInstanceOf(BadJwtException.class);

        decodes(jwt().subject("no-es-uuid").claim("sid", SESSION.toString()).build());
        assertThatThrownBy(() -> decoder.decode("t")).isInstanceOf(BadJwtException.class);

        decodes(jwt().claim("sid", SESSION.toString()).build()); // sin sub
        assertThatThrownBy(() -> decoder.decode("t")).isInstanceOf(BadJwtException.class);
    }

    @Test
    void siLaFirmaOElVencimientoFallanElErrorDelDecodificadorSePropaga() {
        when(delegate.decode("t")).thenThrow(new BadJwtException("vencido"));

        assertThatThrownBy(() -> decoder.decode("t")).isInstanceOf(JwtException.class).hasMessage("vencido");
    }
}
