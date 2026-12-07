package com.galileobank.shared.config;

import com.galileobank.shared.domain.ActiveSessionChecker;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Decodificador que, además de la firma y el vencimiento, exige que el token pertenezca a una <b>sesión abierta</b>.
 *
 * <p>Sin esto un JWT robado valdría hasta vencer aunque el cliente cerrara sesión o expulsara ese dispositivo.
 * Un token sin {@code sid} (o con uno que ya no existe) se rechaza igual que uno vencido: 401.
 */
public class SessionBoundJwtDecoder implements JwtDecoder {

    private final JwtDecoder delegate;
    private final ActiveSessionChecker sessions;

    public SessionBoundJwtDecoder(JwtDecoder delegate, ActiveSessionChecker sessions) {
        this.delegate = delegate;
        this.sessions = sessions;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        Jwt jwt = delegate.decode(token);
        if (!sessionIsOpen(jwt)) {
            // Mensaje genérico: no distingue «cerrada» de «nunca existió».
            throw new BadJwtException("La sesión no está abierta");
        }
        return jwt;
    }

    private boolean sessionIsOpen(Jwt jwt) {
        String sid = jwt.getClaimAsString("sid");
        if (sid == null || jwt.getSubject() == null) {
            return false;
        }
        try {
            return sessions.isActive(UUID.fromString(sid), UUID.fromString(jwt.getSubject()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
