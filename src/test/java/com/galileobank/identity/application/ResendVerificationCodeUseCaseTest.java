package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.VerificationCode;
import com.galileobank.shared.domain.RateLimitedException;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ResendVerificationCodeUseCaseTest {

    private static final Email CORREO = new Email("ana.morales@correo.com");
    private static final VerificationPolicy POLICY = new VerificationPolicy(Duration.ofMinutes(10), Duration.ofSeconds(60), 5);

    @Mock UserRepository users;
    @Mock VerificationCodeRepository codes;
    @Mock VerificationEmailSender emailSender;
    @Mock SecretHasher hasher;
    @Mock CodeGenerator codeGenerator;

    private Clock clock;
    private ResendVerificationCodeUseCase useCase;

    @BeforeEach
    void preparar() {
        clock = Clock.fixed(NOW.plusSeconds(90), ZoneOffset.UTC); // ya pasó la espera de 60 s
        VerificationCodeIssuer issuer = new VerificationCodeIssuer(codes, emailSender, hasher, codeGenerator, clock, POLICY);
        useCase = new ResendVerificationCodeUseCase(users, codes, issuer, clock, POLICY);
    }

    private static User cuentaPendiente() {
        return User.register(UUID.randomUUID(), "ana.morales", "hash-clave", personal(), contact(), NOW);
    }

    private static VerificationCode codigoEnviadoEnNow() {
        return VerificationCode.issue(CORREO, "hash-viejo", NOW, Duration.ofMinutes(10));
    }

    @Test
    void conUnaCuentaPendienteYLaEsperaCumplidaEmiteYEnviaUnCodigoNuevo() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(cuentaPendiente()));
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(codigoEnviadoEnNow()));
        when(codeGenerator.next()).thenReturn("111222");
        when(hasher.hash("111222")).thenReturn("hash-nuevo");

        CodeDispatch result = useCase.execute(CORREO);

        verify(emailSender).send(CORREO, "111222", Duration.ofMinutes(10));
        assertThat(result.maskedEmail()).isEqualTo("ana•••@correo.com");
        assertThat(result.resendInSeconds()).isEqualTo(60);
    }

    @Test
    void siSeIntentaAntesDeLaEsperaRespondeConLosSegundosQueFaltan() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(cuentaPendiente()));
        // Se envió hace 30 s: faltan 30 s.
        VerificationCode reciente = VerificationCode.issue(CORREO, "hash", clock.instant().minusSeconds(30), Duration.ofMinutes(10));
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(reciente));

        assertThatThrownBy(() -> useCase.execute(CORREO))
                .isInstanceOfSatisfying(RateLimitedException.class,
                        e -> {
                            assertThat(e.code()).isEqualTo("REENVIO_MUY_PRONTO");
                            assertThat(e.retryAfter()).isEqualTo(Duration.ofSeconds(30));
                        });

        verifyNoInteractions(emailSender);
    }

    @Test
    void unaCuentaPendienteSinCodigoPrevioRecibeUnoNuevo() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(cuentaPendiente()));
        when(codes.findByEmail(CORREO)).thenReturn(Optional.empty());
        when(codeGenerator.next()).thenReturn("333444");
        when(hasher.hash("333444")).thenReturn("hash");

        useCase.execute(CORREO);

        verify(emailSender).send(CORREO, "333444", Duration.ofMinutes(10));
    }

    @Test
    void unCorreoDesconocidoRecibeLaMismaRespuestaSinEnviarNada() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.empty());

        CodeDispatch result = useCase.execute(CORREO);

        assertThat(result.maskedEmail()).isEqualTo("ana•••@correo.com");
        verifyNoInteractions(emailSender, codes, codeGenerator);
    }

    @Test
    void unaCuentaYaActivaRecibeLaMismaRespuestaSinEnviarNada() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(cuentaPendiente().activate()));

        useCase.execute(CORREO);

        verifyNoInteractions(emailSender, codes, codeGenerator);
        org.mockito.Mockito.verify(codes, org.mockito.Mockito.never()).save(any());
    }
}
