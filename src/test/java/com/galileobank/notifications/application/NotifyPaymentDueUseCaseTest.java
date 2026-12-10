package com.galileobank.notifications.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationPrefs;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.notifications.domain.PrefsChange;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotifyPaymentDueUseCaseTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final NotificationPrefsRepository prefs = mock(NotificationPrefsRepository.class);
    private final NotifyPaymentDueUseCase useCase = new NotifyPaymentDueUseCase(
            notifications, prefs, () -> UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000d1"));

    private Notification run(int days, String amount) {
        when(prefs.get(ANA)).thenReturn(NotificationPrefs.defaults());
        useCase.execute(new NotifyPaymentDueUseCase.Command(ANA, "Electricidad", new BigDecimal(amount), days, NOW));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void creaUnAvisoDePagoSinLeerConElMontoFormateado() {
        Notification n = run(2, "1250");

        assertThat(n.type()).isEqualTo(NotificationType.PAGO);
        assertThat(n.ownerId()).isEqualTo(ANA);
        assertThat(n.title()).isEqualTo("Pago por vencer");
        assertThat(n.detail()).isEqualTo("Electricidad · $1,250.00 · vence en 2 días");
        assertThat(n.read()).isFalse();
        assertThat(n.createdAt()).isEqualTo(NOW);
    }

    @Test
    void elTextoDiceHoyMananaAyerOHaceCuantosDias() {
        assertThat(run(0, "10").detail()).endsWith("vence hoy");
    }

    @Test
    void mananaAyerYHaceVariosDias() {
        for (var caso : java.util.Map.of(1, "vence mañana", -1, "venció ayer", -4, "venció hace 4 días").entrySet()) {
            org.mockito.Mockito.clearInvocations(notifications);
            Notification n = run(caso.getKey(), "10");
            assertThat(n.detail()).endsWith(caso.getValue());
            assertThat(n.title()).isEqualTo(caso.getKey() < 0 ? "Pago vencido" : "Pago por vencer");
        }
    }

    @Test
    void siElClienteApagoLaCategoriaPagosNoSeCreaNada() {
        when(prefs.get(ANA)).thenReturn(
                NotificationPrefs.defaults().with(new PrefsChange(null, null, null, null, false, null, null)));

        useCase.execute(new NotifyPaymentDueUseCase.Command(ANA, "Electricidad", BigDecimal.TEN, 1, NOW));

        verify(notifications, never()).save(any());
    }
}
