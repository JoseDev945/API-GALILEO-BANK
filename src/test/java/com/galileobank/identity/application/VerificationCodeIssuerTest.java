package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.VerificationCode;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VerificationCodeIssuerTest {

    private static final Email CORREO = new Email("ana.morales@correo.com");
    private static final VerificationPolicy POLICY = new VerificationPolicy(Duration.ofMinutes(5), Duration.ofSeconds(45), 5);

    @Mock VerificationCodeRepository codes;
    @Mock VerificationEmailSender emailSender;
    @Mock SecretHasher hasher;
    @Mock CodeGenerator codeGenerator;

    private VerificationCodeIssuer issuer;

    @BeforeEach
    void preparar() {
        issuer = new VerificationCodeIssuer(codes, emailSender, hasher, codeGenerator, Clock.fixed(NOW, ZoneOffset.UTC), POLICY);
    }

    @Test
    void guardaSoloElHashYEnviaElCodigoEnClaro() {
        when(codeGenerator.next()).thenReturn("004821");
        when(hasher.hash("004821")).thenReturn("hash");

        CodeDispatch result = issuer.issue(CORREO);

        ArgumentCaptor<VerificationCode> guardado = ArgumentCaptor.forClass(VerificationCode.class);
        verify(codes).save(guardado.capture());
        assertThat(guardado.getValue().codeHash()).isEqualTo("hash");
        assertThat(guardado.getValue().expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        verify(emailSender).send(CORREO, "004821", Duration.ofMinutes(5));
        assertThat(result.expiresInSeconds()).isEqualTo(300);
        assertThat(result.resendInSeconds()).isEqualTo(45);
    }

    @Test
    void elResultadoSinEnvioNoToucaNingunPuerto() {
        CodeDispatch result = issuer.dispatchResult(CORREO);

        assertThat(result.maskedEmail()).isEqualTo("ana•••@correo.com");
        verifyNoInteractions(codes, emailSender, hasher, codeGenerator);
    }
}
