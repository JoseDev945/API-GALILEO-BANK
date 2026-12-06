package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Envío real por SMTP. El servidor y las credenciales se configuran con las propiedades
 * estándar {@code spring.mail.*} (variables de entorno {@code SPRING_MAIL_HOST},
 * {@code SPRING_MAIL_USERNAME}, {@code SPRING_MAIL_PASSWORD}, ...), que provee el gestor de secretos.
 *
 * <p>Se activa con {@code galileo.mail.mode=smtp}. Si falta la configuración SMTP la aplicación
 * no arranca: es preferible fallar al desplegar que descubrirlo cuando un cliente no recibe su código.
 */
@Component
@ConditionalOnProperty(name = "galileo.mail.mode", havingValue = "smtp")
class SmtpVerificationEmailSender implements VerificationEmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    SmtpVerificationEmailSender(JavaMailSender mailSender, @Value("${galileo.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(Email to, String code, Duration validFor) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to.value());
        message.setSubject("Tu código de verificación de Galileo BANK");
        message.setText("""
                Hola,

                Tu código de verificación es: %s

                Vence en %d minutos. Si no solicitaste crear una cuenta, ignora este mensaje.

                Por tu seguridad, nunca compartas este código con nadie, ni siquiera con personal del banco.

                Galileo BANK
                """.formatted(code, validFor.toMinutes()));
        mailSender.send(message);
    }
}
