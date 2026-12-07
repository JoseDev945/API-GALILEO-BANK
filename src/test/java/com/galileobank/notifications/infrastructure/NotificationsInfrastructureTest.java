package com.galileobank.notifications.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.galileobank.identity.events.PasswordChanged;
import com.galileobank.movements.events.MovementRecorded;
import com.galileobank.notifications.application.NotifyMovementUseCase;
import com.galileobank.notifications.application.NotifySecurityUseCase;
import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationPrefs;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.notifications.domain.PrefsChange;
import com.galileobank.shared.domain.NotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationsInfrastructureTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final Instant T = Instant.parse("2026-12-06T10:00:00Z");

    private final InMemoryNotificationRepository repository = new InMemoryNotificationRepository();
    private final InMemoryNotificationPrefsRepository prefs = new InMemoryNotificationPrefsRepository();

    private static Notification notification(UUID owner, String title, String at) {
        return Notification.unread(UUID.randomUUID(), owner, NotificationType.MOVIMIENTO, title, "detalle",
                Instant.parse(at));
    }

    @Test
    void devuelveSoloLasDelClienteDeLaMasRecienteALaMasAntiguaYUsaElOrdenDeLlegadaAIgualInstante() {
        Notification vieja = notification(ANA, "vieja", "2026-12-01T10:00:00Z");
        Notification nueva = notification(ANA, "nueva", "2026-12-06T10:00:00Z");
        Notification igualA = notification(ANA, "igual A", "2026-12-03T10:00:00Z");
        Notification igualB = notification(ANA, "igual B", "2026-12-03T10:00:00Z");
        repository.save(vieja);
        repository.save(igualA);
        repository.save(igualB);
        repository.save(nueva);
        repository.save(notification(LUIS, "de otro", "2026-12-05T10:00:00Z"));
        repository.save(igualA); // guardar de nuevo no la cambia de lugar

        assertThat(repository.findByOwner(ANA)).containsExactly(nueva, igualB, igualA, vieja);
        assertThat(repository.findById(nueva.id())).contains(nueva);
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void updateCambiaYUnaInexistenteEsNotFound() {
        Notification n = notification(ANA, "x", "2026-12-06T10:00:00Z");
        repository.save(n);

        assertThat(repository.update(n.id(), Notification::markRead).read()).isTrue();
        assertThat(repository.findById(n.id()).orElseThrow().read()).isTrue();
        assertThatThrownBy(() -> repository.update(UUID.randomUUID(), x -> x))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.code()).isEqualTo("NOTIFICACION_NO_ENCONTRADA"));
    }

    @Test
    void marcarTodasLeidasSoloTocaLasDelClienteYCuentaLasQueEstabanSinLeer() {
        Notification yaLeida = notification(ANA, "leída", "2026-12-01T10:00:00Z").markRead();
        repository.save(yaLeida);
        repository.save(notification(ANA, "a", "2026-12-02T10:00:00Z"));
        repository.save(notification(ANA, "b", "2026-12-03T10:00:00Z"));
        Notification deLuis = notification(LUIS, "de luis", "2026-12-04T10:00:00Z");
        repository.save(deLuis);

        assertThat(repository.markAllRead(ANA)).isEqualTo(2);
        assertThat(repository.findByOwner(ANA)).allMatch(Notification::read);
        assertThat(repository.findById(deLuis.id()).orElseThrow().read()).isFalse();
        assertThat(repository.markAllRead(ANA)).isZero(); // idempotente
    }

    @Test
    void sinPreferenciasGuardadasSeDevuelvenLasPredeterminadasYUpdateParteDeEllas() {
        assertThat(prefs.get(ANA)).isEqualTo(NotificationPrefs.defaults());

        NotificationPrefs changed =
                prefs.update(ANA, p -> p.with(new PrefsChange(null, null, true, null, null, null, null)));

        assertThat(changed.sms()).isTrue();
        assertThat(changed.push()).isTrue();
        assertThat(prefs.get(ANA)).isEqualTo(changed);
        assertThat(prefs.get(LUIS)).isEqualTo(NotificationPrefs.defaults()); // las de otro no cambian
    }

    @Test
    void dosCambiosSimultaneosDePreferenciasDistintasNoSePisan() throws Exception {
        for (int vuelta = 0; vuelta < 200; vuelta++) {
            InMemoryNotificationPrefsRepository repo = new InMemoryNotificationPrefsRepository();
            CountDownLatch salida = new CountDownLatch(1);

            try (var pool = Executors.newFixedThreadPool(2)) {
                pool.submit(() -> {
                    salida.await();
                    return repo.update(ANA, p -> p.with(new PrefsChange(false, null, null, null, null, null, null)));
                });
                pool.submit(() -> {
                    salida.await();
                    return repo.update(ANA, p -> p.with(new PrefsChange(null, null, true, null, null, null, null)));
                });
                salida.countDown();
            }

            assertThat(repo.get(ANA).push()).as("vuelta %d", vuelta).isFalse();
            assertThat(repo.get(ANA).sms()).as("vuelta %d", vuelta).isTrue();
        }
    }

    @Test
    void alCambiarLaClaveSeAvisaAlClienteSinDatosSensibles() {
        NotifySecurityUseCase notify = mock(NotifySecurityUseCase.class);

        new PasswordChangedListener(notify).on(new PasswordChanged(ANA, T));

        ArgumentCaptor<NotifySecurityUseCase.Command> command = ArgumentCaptor.forClass(NotifySecurityUseCase.Command.class);
        verify(notify).execute(command.capture());
        assertThat(command.getValue().ownerId()).isEqualTo(ANA);
        assertThat(command.getValue().title()).isEqualTo("Contraseña actualizada");
        assertThat(command.getValue().detail()).contains("Si no fuiste tú");
        assertThat(command.getValue().occurredAt()).isEqualTo(T);
    }

    @Test
    void alAsentarseUnMovimientoSeNotificaAlCliente() {
        NotifyMovementUseCase notify = mock(NotifyMovementUseCase.class);

        new MovementRecordedListener(notify).on(
                new MovementRecorded(UUID.randomUUID(), ANA, UUID.randomUUID(), "Compra", new BigDecimal("-54.20"), T));

        verify(notify).execute(new NotifyMovementUseCase.Command(ANA, "Compra", new BigDecimal("-54.20"), T));
    }
}
