package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Sustituto de desarrollo: en lugar de enviar un correo, escribe el código en el log para
 * poder probar el flujo sin un servidor SMTP.
 *
 * <p><b>Seguridad:</b> mostrar códigos en logs es inaceptable en producción. Solo se activa con
 * {@code galileo.mail.mode=log} (valor por defecto) y el perfil {@code prod} lo cambia a {@code smtp}.
 */
@Component
@ConditionalOnProperty(name = "galileo.mail.mode", havingValue = "log", matchIfMissing = true)
class LogVerificationEmailSender implements VerificationEmailSender {

    private static final Logger log = LoggerFactory.getLogger(LogVerificationEmailSender.class);

    @Override
    public void send(Email to, String code, Duration validFor) {
        log.warn("[SOLO DESARROLLO] Código de verificación para {}: {} (vence en {} min)",
                to.masked(), code, validFor.toMinutes());
    }
}
