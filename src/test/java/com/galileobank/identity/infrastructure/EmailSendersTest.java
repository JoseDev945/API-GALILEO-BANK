package com.galileobank.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.galileobank.identity.domain.Email;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailSendersTest {

    private final Email correo = new Email("ana.morales@correo.com");

    @Test
    void elEnvioSmtpArmaUnMensajeConElCodigoYLaVigencia() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SmtpVerificationEmailSender sender = new SmtpVerificationEmailSender(mailSender, "no-reply@galileobank.example");

        sender.send(correo, "004821", Duration.ofMinutes(10));

        ArgumentCaptor<SimpleMailMessage> enviado = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(enviado.capture());
        SimpleMailMessage mensaje = enviado.getValue();
        assertThat(mensaje.getFrom()).isEqualTo("no-reply@galileobank.example");
        assertThat(mensaje.getTo()).containsExactly("ana.morales@correo.com");
        assertThat(mensaje.getSubject()).contains("código de verificación");
        assertThat(mensaje.getText()).contains("004821").contains("10 minutos").contains("nunca compartas");
    }

    @Test
    void elEnvioDeDesarrolloEscribeElCodigoEnElLogConElCorreoOfuscado() {
        Logger logger = (Logger) LoggerFactory.getLogger(LogVerificationEmailSender.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new LogVerificationEmailSender().send(correo, "004821", Duration.ofMinutes(10));

            assertThat(appender.list).hasSize(1);
            String mensaje = appender.list.get(0).getFormattedMessage();
            assertThat(mensaje).contains("004821").contains("ana•••@correo.com").doesNotContain("ana.morales@");
        } finally {
            logger.detachAppender(appender);
        }
    }
}
