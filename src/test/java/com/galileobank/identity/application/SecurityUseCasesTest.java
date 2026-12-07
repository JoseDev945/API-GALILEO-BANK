package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.SecurityChange;
import com.galileobank.identity.domain.SecurityProfile;
import com.galileobank.identity.domain.SecuritySettings;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.events.PasswordChanged;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.NotFoundException;
import com.galileobank.shared.domain.RateLimitedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SecurityUseCasesTest {

    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID SESSION = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");
    private static final Instant CHANGED = Instant.parse("2026-12-06T15:42:10Z");

    private final UserRepository users = mock(UserRepository.class);
    private final SecurityProfileRepository profiles = mock(SecurityProfileRepository.class);
    private final SecretHasher hasher = mock(SecretHasher.class);
    private final LoginAttemptLimiter limiter = mock(LoginAttemptLimiter.class);
    private final EventPublisher events = mock(EventPublisher.class);
    private final SessionRepository sessions = mock(SessionRepository.class);
    private final User ana = User.register(ID, "ana.morales", "hash-viejo", personal(), contact(), NOW).activate();
    private final ChangePasswordUseCase change = new ChangePasswordUseCase(
            users, profiles, sessions, hasher, limiter, events, Clock.fixed(CHANGED, ZoneOffset.UTC));

    @Test
    void sinCambiosLaFechaDeLaClaveEsLaDeAltaYConCambiosLaDelCambio() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        GetSecurityUseCase get = new GetSecurityUseCase(users, profiles);

        when(profiles.get(ID)).thenReturn(SecurityProfile.initial());
        assertThat(get.execute(ID)).isEqualTo(new GetSecurityUseCase.View(SecuritySettings.defaults(), NOW));

        when(profiles.get(ID)).thenReturn(SecurityProfile.initial().passwordChangedAt(CHANGED));
        assertThat(get.execute(ID).passwordChangedAt()).isEqualTo(CHANGED);
    }

    @Test
    void sinPerfilNoSePuedeConsultarLaSeguridad() {
        when(users.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new GetSecurityUseCase(users, profiles).execute(ID))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.code()).isEqualTo("PERFIL_NO_ENCONTRADO"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void actualizaSoloLosInterruptoresEnviados() {
        when(profiles.update(eq(ID), any())).thenAnswer(inv ->
                ((UnaryOperator<SecurityProfile>) inv.getArgument(1)).apply(SecurityProfile.initial()));

        SecuritySettings result = new UpdateSecuritySettingsUseCase(profiles)
                .execute(ID, new SecurityChange(null, true, null));

        assertThat(result).isEqualTo(new SecuritySettings(true, true, true));
    }

    @Test
    @SuppressWarnings("unchecked")
    void cambiaLaClaveGuardaElHashNuevoLaFechaYAvisa() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        when(hasher.matches("Actual-123", "hash-viejo")).thenReturn(true);
        when(hasher.hash("Nueva-12345")).thenReturn("hash-nuevo");
        when(limiter.registerAttempt(any())).thenReturn(Optional.empty());

        change.execute(ID, SESSION, "Actual-123", "Nueva-12345");

        ArgumentCaptor<UnaryOperator<User>> userChange = ArgumentCaptor.forClass(UnaryOperator.class);
        ArgumentCaptor<UnaryOperator<SecurityProfile>> profileChange = ArgumentCaptor.forClass(UnaryOperator.class);
        var order = inOrder(users, profiles, sessions, limiter, events);
        order.verify(users).update(eq(ID), userChange.capture());
        order.verify(profiles).update(eq(ID), profileChange.capture());
        order.verify(sessions).removeAllExcept(ID, SESSION); // las demás sesiones se cierran
        order.verify(limiter).reset("cambio-clave:" + ID);
        order.verify(events).publish(new PasswordChanged(ID, CHANGED));
        assertThat(userChange.getValue().apply(ana).passwordHash()).isEqualTo("hash-nuevo");
        assertThat(profileChange.getValue().apply(SecurityProfile.initial()).passwordChangedAt()).isEqualTo(CHANGED);
    }

    @Test
    void unaClaveActualIncorrectaNoCambiaNadaNiAvisa() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        when(hasher.matches("mala", "hash-viejo")).thenReturn(false);
        when(limiter.registerAttempt(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> change.execute(ID, SESSION, "mala", "Nueva-12345"))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("CLAVE_ACTUAL_INCORRECTA"));
        verify(users, never()).update(any(), any());
        verify(sessions, never()).removeAllExcept(any(), any());
        verify(limiter, never()).reset(any()); // el fallo sigue contando
        verify(events, never()).publish(any());
    }

    @Test
    void laClaveNuevaDebeSerDistintaDeLaActual() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        when(hasher.matches("Misma-12345", "hash-viejo")).thenReturn(true);
        when(limiter.registerAttempt(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> change.execute(ID, SESSION, "Misma-12345", "Misma-12345"))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("CLAVE_NUEVA_IGUAL"));
        verify(users, never()).update(any(), any());
        verify(sessions, never()).removeAllExcept(any(), any());
    }

    @Test
    void pasadoElLimiteDeIntentosSeRespondeAntesDeMirarLaClave() {
        when(limiter.registerAttempt("cambio-clave:" + ID)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThatThrownBy(() -> change.execute(ID, SESSION, "x", "Nueva-12345"))
                .isInstanceOfSatisfying(RateLimitedException.class,
                        e -> assertThat(e.code()).isEqualTo("DEMASIADOS_INTENTOS_CLAVE"));
        verify(users, never()).findById(any());
        verify(hasher, never()).matches(any(), any());
    }

    @Test
    void sinPerfilNoSePuedeCambiarLaClave() {
        when(limiter.registerAttempt(any())).thenReturn(Optional.empty());
        when(users.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> change.execute(ID, SESSION, "x", "Nueva-12345")).isInstanceOf(NotFoundException.class);
    }
}
