package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import com.galileobank.identity.domain.VerificationCode;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.EventPublisher;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VerifyEmailUseCaseTest {

    private static final Email CORREO = new Email("ana.morales@correo.com");
    private static final VerificationPolicy POLICY = new VerificationPolicy(Duration.ofMinutes(10), Duration.ofSeconds(60), 3);

    @Mock UserRepository users;
    @Mock VerificationCodeRepository codes;
    @Mock SecretHasher hasher;
    @Mock EventPublisher events;

    private VerifyEmailUseCase useCase;

    @BeforeEach
    void preparar() {
        // El constructor calcula un hash señuelo (mismo patrón que LoginUseCase).
        when(hasher.hash(any())).thenReturn("hash-senuelo");
        useCase = new VerifyEmailUseCase(users, codes, hasher, Clock.fixed(NOW.plusSeconds(30), ZoneOffset.UTC), POLICY, events);
    }

    private static VerificationCode codigoVigente() {
        return VerificationCode.issue(CORREO, "hash-codigo", NOW, Duration.ofMinutes(10));
    }

    private static User cuentaPendiente() {
        return User.register(UUID.randomUUID(), "ana.morales", "hash-clave", personal(), contact(), NOW);
    }

    @Test
    void conElCodigoCorrectoActivaLaCuentaYConsumeElCodigo() {
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(codigoVigente()));
        when(hasher.matches("004821", "hash-codigo")).thenReturn(true);
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(cuentaPendiente()));

        User result = useCase.execute(new VerifyEmailCommand(CORREO, "004821"));

        assertThat(result.status()).isEqualTo(UserStatus.ACTIVE);
        ArgumentCaptor<User> guardado = ArgumentCaptor.forClass(User.class);
        verify(users).save(guardado.capture());
        assertThat(guardado.getValue().status()).isEqualTo(UserStatus.ACTIVE);
        verify(codes).delete(CORREO); // un código solo sirve una vez

        ArgumentCaptor<UserActivated> evento = ArgumentCaptor.forClass(UserActivated.class);
        verify(events).publish(evento.capture());
        assertThat(evento.getValue().userId()).isEqualTo(result.id());
        assertThat(evento.getValue().occurredAt()).isEqualTo(NOW.plusSeconds(30));
    }

    @Test
    void unCodigoIncorrectoSumaUnIntento() {
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(codigoVigente()));
        when(hasher.matches("000000", "hash-codigo")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "000000")))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("CODIGO_INVALIDO");

        ArgumentCaptor<VerificationCode> guardado = ArgumentCaptor.forClass(VerificationCode.class);
        verify(codes).save(guardado.capture());
        assertThat(guardado.getValue().attempts()).isEqualTo(1);
        verify(users, never()).save(any());
        verify(events, never()).publish(any()); // sin activación no hay evento
    }

    @Test
    void siElCorreoNoTieneCodigoRespondeComoSiElCodigoFueraIncorrecto() {
        when(codes.findByEmail(CORREO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "123456")))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("CODIGO_INVALIDO");

        verify(users, never()).save(any());
        verify(events, never()).publish(any()); // sin activación no hay evento
    }

    @Test
    void elMensajeDeCodigoIncorrectoEsIdenticoSeaCualSeaElEstadoDelCorreo() {
        // H-01: ni el texto puede distinguir un correo pendiente de uno inexistente
        // (antes el pendiente decía "Te quedan N intentos").
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(codigoVigente()));
        when(hasher.matches("000000", "hash-codigo")).thenReturn(false);
        Throwable conCodigoPendiente = catchThrowable(() -> useCase.execute(new VerifyEmailCommand(CORREO, "000000")));

        Email otro = new Email("no.existe@correo.com");
        when(codes.findByEmail(otro)).thenReturn(Optional.empty());
        Throwable sinCodigo = catchThrowable(() -> useCase.execute(new VerifyEmailCommand(otro, "000000")));

        assertThat(conCodigoPendiente).isInstanceOf(BusinessRuleException.class);
        assertThat(sinCodigo).isInstanceOf(BusinessRuleException.class);
        assertThat(conCodigoPendiente.getMessage()).isEqualTo(sinCodigo.getMessage());
        assertThat(conCodigoPendiente.getMessage()).doesNotContainPattern("\\d");
    }

    @Test
    void sinCodigoPendienteIgualGastaUnaComparacionContraElHashSenuelo() {
        // H-02: el camino "correo inexistente" debe costar lo mismo que el de "código incorrecto",
        // así que se compara una vez contra el hash señuelo.
        when(codes.findByEmail(CORREO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "123456")))
                .extracting("code").isEqualTo("CODIGO_INVALIDO");

        verify(hasher, times(1)).matches("123456", "hash-senuelo");
    }

    @Test
    void conCodigoPendienteIncorrectoTambienHaceUnaSolaComparacion() {
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(codigoVigente()));
        when(hasher.matches("000000", "hash-codigo")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "000000")))
                .extracting("code").isEqualTo("CODIGO_INVALIDO");

        verify(hasher, times(1)).matches(any(), any());
    }

    @Test
    void unCodigoVencidoSeRechazaSinProbarloContraElHash() {
        VerificationCode viejo = VerificationCode.issue(CORREO, "hash-codigo", NOW.minus(Duration.ofHours(1)), Duration.ofMinutes(10));
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(viejo));

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "004821")))
                .extracting("code").isEqualTo("CODIGO_EXPIRADO");

        verify(users, never()).save(any());
        verify(events, never()).publish(any()); // sin activación no hay evento
    }

    @Test
    void unCodigoBloqueadoSeRechazaAunqueElValorSeaCorrecto() {
        VerificationCode bloqueado = codigoVigente().withFailedAttempt().withFailedAttempt().withFailedAttempt();
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(bloqueado));

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "004821")))
                .extracting("code").isEqualTo("CODIGO_BLOQUEADO");

        verify(users, never()).save(any());
        verify(events, never()).publish(any()); // sin activación no hay evento
        verify(codes, never()).save(any());
    }

    @Test
    void siElCodigoExisteSinCuentaAsociadaFallaConElMismoErrorGenerico() {
        when(codes.findByEmail(CORREO)).thenReturn(Optional.of(codigoVigente()));
        when(hasher.matches("004821", "hash-codigo")).thenReturn(true);
        when(users.findByEmail(CORREO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(new VerifyEmailCommand(CORREO, "004821")))
                .extracting("code").isEqualTo("CODIGO_INVALIDO");
    }
}
