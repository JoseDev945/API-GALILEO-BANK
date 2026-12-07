package com.galileobank.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.DeviceInfo;
import com.galileobank.identity.domain.Session;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionUseCasesTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final Instant NOW = Instant.parse("2026-12-06T15:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final SessionRepository sessions = mock(SessionRepository.class);

    private static Session session(UUID owner, Instant lastSeen, Instant expires) {
        return Session.open(UUID.randomUUID(), owner, DeviceInfo.UNKNOWN, lastSeen, expires).seenAt(lastSeen);
    }

    // --- listar ---

    @Test
    void laDelDispositivoActualVaPrimeroYElRestoDeLaMasRecienteALaMasAntigua() {
        Session vieja = session(ANA, NOW.minusSeconds(7200), NOW.plusSeconds(600));
        Session actual = session(ANA, NOW.minusSeconds(9000), NOW.plusSeconds(600));
        Session reciente = session(ANA, NOW.minusSeconds(60), NOW.plusSeconds(600));
        when(sessions.findByUser(ANA)).thenReturn(List.of(vieja, reciente, actual));

        var views = new ListDevicesUseCase(sessions, CLOCK).execute(ANA, actual.id());

        assertThat(views).extracting(v -> v.session().id()).containsExactly(actual.id(), reciente.id(), vieja.id());
        assertThat(views).extracting(ListDevicesUseCase.DeviceView::current).containsExactly(true, false, false);
    }

    @Test
    void noMuestraLasSesionesVencidas() {
        Session vencida = session(ANA, NOW.minusSeconds(7200), NOW.minusSeconds(1));
        Session viva = session(ANA, NOW.minusSeconds(60), NOW.plusSeconds(600));
        when(sessions.findByUser(ANA)).thenReturn(List.of(vencida, viva));

        var views = new ListDevicesUseCase(sessions, CLOCK).execute(ANA, viva.id());

        assertThat(views).extracting(v -> v.session().id()).containsExactly(viva.id());
    }

    // --- cerrar otro dispositivo ---

    @Test
    void cerrarOtroDispositivoLoQuitaDelCliente() {
        UUID actual = UUID.randomUUID();
        Session otra = session(ANA, NOW, NOW.plusSeconds(600));
        when(sessions.removeByIdAndUser(otra.id(), ANA)).thenReturn(Optional.of(otra));

        new RevokeDeviceUseCase(sessions).execute(ANA, actual, otra.id());

        verify(sessions).removeByIdAndUser(otra.id(), ANA);
    }

    @Test
    void elDispositivoActualNoSeCierraPorAquiYNoSeToca() {
        UUID actual = UUID.randomUUID();

        assertThatThrownBy(() -> new RevokeDeviceUseCase(sessions).execute(ANA, actual, actual))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.code()).isEqualTo("DISPOSITIVO_ACTUAL"));
        verify(sessions, never()).removeByIdAndUser(any(), any());
    }

    @Test
    void unDispositivoAjenoOInexistenteDaLaMismaRespuesta() {
        when(sessions.removeByIdAndUser(any(), any())).thenReturn(Optional.empty());
        var useCase = new RevokeDeviceUseCase(sessions);

        for (UUID id : new UUID[] {UUID.randomUUID(), UUID.randomUUID()}) {
            assertThatThrownBy(() -> useCase.execute(ANA, UUID.randomUUID(), id))
                    .isInstanceOfSatisfying(NotFoundException.class,
                            e -> assertThat(e.code()).isEqualTo("DISPOSITIVO_NO_ENCONTRADO"));
        }
    }

    // --- cerrar sesión ---

    @Test
    void cerrarSesionQuitaLaDelClienteYEsIdempotente() {
        UUID id = UUID.randomUUID();
        when(sessions.removeByIdAndUser(id, ANA)).thenReturn(Optional.empty());

        new LogoutUseCase(sessions).execute(ANA, id); // ya estaba cerrada: no falla

        verify(sessions).removeByIdAndUser(id, ANA);
    }

    // --- comprobar en cada petición ---

    @Test
    void unaSesionAbiertaDelClienteEsActiva() {
        Session s = session(ANA, NOW.minusSeconds(10), NOW.plusSeconds(600));
        when(sessions.findById(s.id())).thenReturn(Optional.of(s));

        assertThat(new SessionChecker(sessions, CLOCK).isActive(s.id(), ANA)).isTrue();
    }

    @Test
    void ajenaInexistenteOVencidaNoEsActiva() {
        Session deAna = session(ANA, NOW.minusSeconds(10), NOW.plusSeconds(600));
        Session vencida = session(ANA, NOW.minusSeconds(7200), NOW);
        when(sessions.findById(deAna.id())).thenReturn(Optional.of(deAna));
        when(sessions.findById(vencida.id())).thenReturn(Optional.of(vencida));
        when(sessions.findById(any(UUID.class))).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            return id.equals(deAna.id()) ? Optional.of(deAna) : id.equals(vencida.id()) ? Optional.of(vencida) : Optional.empty();
        });
        var checker = new SessionChecker(sessions, CLOCK);

        assertThat(checker.isActive(deAna.id(), LUIS)).isFalse();
        assertThat(checker.isActive(UUID.randomUUID(), ANA)).isFalse();
        assertThat(checker.isActive(vencida.id(), ANA)).isFalse();
    }

    @Test
    void anotaLaActividadComoMuchoUnaVezPorMinuto() {
        Session reciente = session(ANA, NOW.minusSeconds(59), NOW.plusSeconds(600));
        Session pasado = session(ANA, NOW.minusSeconds(60), NOW.plusSeconds(600));
        when(sessions.findById(reciente.id())).thenReturn(Optional.of(reciente));
        when(sessions.findById(pasado.id())).thenReturn(Optional.of(pasado));
        var checker = new SessionChecker(sessions, CLOCK);

        checker.isActive(reciente.id(), ANA);
        verify(sessions, never()).touch(any(), any());

        checker.isActive(pasado.id(), ANA);
        verify(sessions).touch(pasado.id(), NOW);
    }
}
