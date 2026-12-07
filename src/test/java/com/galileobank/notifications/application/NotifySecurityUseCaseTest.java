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
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotifySecurityUseCaseTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID NOTIFICATION_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000d1");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final NotificationPrefsRepository prefs = mock(NotificationPrefsRepository.class);
    private final NotifySecurityUseCase useCase = new NotifySecurityUseCase(notifications, prefs, () -> NOTIFICATION_ID);

    @Test
    void creaUnAvisoDeSeguridadSinLeer() {
        when(prefs.get(ANA)).thenReturn(NotificationPrefs.defaults());

        useCase.execute(new NotifySecurityUseCase.Command(ANA, "Contraseña actualizada", "Detalle", NOW));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertThat(saved.getValue().id()).isEqualTo(NOTIFICATION_ID);
        assertThat(saved.getValue().ownerId()).isEqualTo(ANA);
        assertThat(saved.getValue().type()).isEqualTo(NotificationType.SEGURIDAD);
        assertThat(saved.getValue().title()).isEqualTo("Contraseña actualizada");
        assertThat(saved.getValue().detail()).isEqualTo("Detalle");
        assertThat(saved.getValue().createdAt()).isEqualTo(NOW);
        assertThat(saved.getValue().read()).isFalse();
    }

    @Test
    void siElClienteApagoLaCategoriaSeguridadNoSeCreaNada() {
        when(prefs.get(ANA)).thenReturn(
                NotificationPrefs.defaults().with(new PrefsChange(null, null, null, null, null, false, null)));

        useCase.execute(new NotifySecurityUseCase.Command(ANA, "Contraseña actualizada", "Detalle", NOW));

        verify(notifications, never()).save(any());
    }
}
