package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.Session;
import com.galileobank.identity.domain.User;
import org.mockito.ArgumentCaptor;
import com.galileobank.shared.domain.ForbiddenException;
import com.galileobank.shared.domain.RateLimitedException;
import com.galileobank.shared.domain.UnauthorizedException;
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
class LoginUseCaseTest {

    private static final LoginCommand COMMAND = new LoginCommand("ana.morales", "Contraseña-123");
    private static final AccessToken TOKEN = new AccessToken("jwt", 3600);
    private static final UUID SESSION_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");

    @Mock UserRepository users;
    @Mock SecretHasher hasher;
    @Mock TokenIssuer tokens;
    @Mock LoginAttemptLimiter limiter;
    @Mock SessionRepository sessions;

    private LoginUseCase useCase;

    @BeforeEach
    void preparar() {
        when(hasher.hash("contraseña-señuelo-sin-uso")).thenReturn("hash-señuelo");
        // Por defecto el límite no bloquea; las pruebas de H-03 lo sobrescriben.
        lenient().when(limiter.registerAttempt(any())).thenReturn(Optional.empty());
        useCase = new LoginUseCase(users, hasher, tokens, limiter, sessions, () -> SESSION_ID, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static User cuenta() {
        return User.register(UUID.randomUUID(), "ana.morales", "hash-clave", personal(), contact(), NOW);
    }

    @Test
    void conCredencialesCorrectasDeUnaCuentaActivaEmiteElToken() {
        User activa = cuenta().activate();
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(activa));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(true);
        when(tokens.issue(activa, SESSION_ID)).thenReturn(TOKEN);

        assertThat(useCase.execute(COMMAND)).isEqualTo(TOKEN);
    }

    @Test
    void cadaInicioDeSesionAbreUnaSesionConElDispositivoYLaVigenciaDelToken() {
        User activa = cuenta().activate();
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(activa));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(true);
        when(tokens.issue(activa, SESSION_ID)).thenReturn(TOKEN);
        String chromeAndroid = "Mozilla/5.0 (Linux; Android 14; SM-A546B) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36";

        useCase.execute(new LoginCommand("ana.morales", "Contraseña-123", chromeAndroid));

        ArgumentCaptor<Session> saved = ArgumentCaptor.forClass(Session.class);
        verify(sessions).save(saved.capture());
        assertThat(saved.getValue().id()).isEqualTo(SESSION_ID);
        assertThat(saved.getValue().userId()).isEqualTo(activa.id());
        assertThat(saved.getValue().deviceName()).isEqualTo("Chrome en Android");
        assertThat(saved.getValue().mobile()).isTrue();
        assertThat(saved.getValue().createdAt()).isEqualTo(NOW);
        assertThat(saved.getValue().expiresAt()).isEqualTo(NOW.plusSeconds(3600));
        verify(sessions).prune(activa.id(), NOW, LoginUseCase.MAX_SESSIONS_PER_USER);
    }


    @Test
    void unaClaveIncorrectaDaCredencialesInvalidasSinEmitirToken() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(cuenta().activate()));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code").isEqualTo("CREDENCIALES_INVALIDAS");
        verifyNoInteractions(tokens);
    }

    @Test
    void unUsuarioInexistenteDaElMismoErrorYGastaElMismoTrabajoDeHash() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.empty());
        when(hasher.matches("Contraseña-123", "hash-señuelo")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code").isEqualTo("CREDENCIALES_INVALIDAS");
        // Se comparó contra el hash señuelo: tarda lo mismo que con un usuario real.
        verify(hasher).matches("Contraseña-123", "hash-señuelo");
        verifyNoInteractions(tokens);
    }

    @Test
    void conLaClaveCorrectaPeroSinVerificarElCorreoRespondeProhibido() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(cuenta()));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(ForbiddenException.class)
                .extracting("code").isEqualTo("CUENTA_NO_VERIFICADA");
        verify(tokens, never()).issue(any(), any());
        verify(sessions, never()).save(any());
    }

    @Test
    void unaClaveIncorrectaEnUnaCuentaSinVerificarNoRevelaQueFaltaVerificar() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(cuenta()));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void conElLimiteAgotadoRespondeTooManyRequestsSinTocarUsuariosNiClaves() {
        // H-03: bloqueado, ni siquiera se mira si el usuario existe ni se prueba la clave.
        when(limiter.registerAttempt("ana.morales")).thenReturn(Optional.of(Duration.ofSeconds(120)));

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(RateLimitedException.class)
                .extracting("code").isEqualTo("DEMASIADOS_INTENTOS_LOGIN");
        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOfSatisfying(RateLimitedException.class,
                        e -> assertThat(e.retryAfter()).isEqualTo(Duration.ofSeconds(120)));
        verifyNoInteractions(users, tokens);
        verify(hasher, never()).matches(any(), any());
        verify(limiter, never()).reset(any());
    }

    @Test
    void elBloqueoDaLaMismaRespuestaSeaCualSeaElUsuario() {
        when(limiter.registerAttempt(any())).thenReturn(Optional.of(Duration.ofSeconds(60)));

        Throwable existente = org.assertj.core.api.Assertions.catchThrowable(() -> useCase.execute(COMMAND));
        Throwable inexistente = org.assertj.core.api.Assertions.catchThrowable(
                () -> useCase.execute(new LoginCommand("no.existe", "x")));

        assertThat(existente).hasMessage(inexistente.getMessage());
    }

    @Test
    void cadaIntentoSeCuentaAntesDeComprobarLaClave() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(COMMAND)).isInstanceOf(UnauthorizedException.class);

        verify(limiter).registerAttempt("ana.morales");
        verify(limiter, never()).reset(any()); // un fallo no reinicia el contador
    }

    @Test
    void unaClaveCorrectaReiniciaElContador() {
        User activa = cuenta().activate();
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(activa));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(true);
        when(tokens.issue(activa, SESSION_ID)).thenReturn(TOKEN);

        useCase.execute(COMMAND);

        verify(limiter).reset("ana.morales");
    }

    @Test
    void elComandoYElTokenNoExponenSecretosEnSuToString() {
        assertThat(COMMAND.toString()).doesNotContain("Contraseña-123");
        assertThat(TOKEN.toString()).doesNotContain("jwt");
    }
}
