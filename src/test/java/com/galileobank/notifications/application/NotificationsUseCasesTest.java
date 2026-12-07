package com.galileobank.notifications.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationPrefs;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.notifications.domain.PrefsChange;
import com.galileobank.shared.domain.NotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationsUseCasesTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final UUID NOTIFICATION_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000d1");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final NotificationPrefsRepository prefs = mock(NotificationPrefsRepository.class);

    private Notification notifying(String amount, String title) {
        when(prefs.get(ANA)).thenReturn(NotificationPrefs.defaults());
        new NotifyMovementUseCase(notifications, prefs, () -> NOTIFICATION_ID)
                .execute(new NotifyMovementUseCase.Command(ANA, title, new BigDecimal(amount), NOW));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void unIngresoAvisaDineroRecibidoConElMontoFormateado() {
        Notification n = notifying("1250.00", "Depósito de salario");

        assertThat(n.id()).isEqualTo(NOTIFICATION_ID);
        assertThat(n.ownerId()).isEqualTo(ANA);
        assertThat(n.type()).isEqualTo(NotificationType.MOVIMIENTO);
        assertThat(n.title()).isEqualTo("Dinero recibido");
        assertThat(n.detail()).isEqualTo("Depósito de salario · +$1,250.00");
        assertThat(n.createdAt()).isEqualTo(NOW);
        assertThat(n.read()).isFalse();
    }

    @Test
    void unGastoAvisaElCargoConSignoMenosYSeparadorDeMiles() {
        Notification n = notifying("-54.2", "Compra en supermercado");

        assertThat(n.title()).isEqualTo("Cargo en tu cuenta");
        assertThat(n.detail()).isEqualTo("Compra en supermercado · −$54.20");
    }

    @Test
    void losMontosGrandesLlevanSeparadorDeMilesEnCadaGrupo() {
        Notification n = notifying("-1234567.89", "Grande");

        assertThat(n.detail()).isEqualTo("Grande · −$1,234,567.89");
    }

    @Test
    void siElClienteApagoLaCategoriaMovimientosNoSeCreaNada() {
        when(prefs.get(ANA)).thenReturn(
                NotificationPrefs.defaults().with(new PrefsChange(null, null, null, false, null, null, null)));

        new NotifyMovementUseCase(notifications, prefs, () -> NOTIFICATION_ID)
                .execute(new NotifyMovementUseCase.Command(ANA, "Compra", new BigDecimal("-1"), NOW));

        verify(notifications, never()).save(any());
    }

    @Test
    void listaLasDelClienteDelToken() {
        Notification n = Notification.unread(NOTIFICATION_ID, ANA, NotificationType.PAGO, "Pago", "Vence pronto", NOW);
        when(notifications.findByOwner(ANA)).thenReturn(List.of(n));

        assertThat(new ListNotificationsUseCase(notifications).execute(ANA)).containsExactly(n);
    }

    @Test
    @SuppressWarnings("unchecked")
    void marcaLeidaUnaPropia() {
        Notification n = Notification.unread(NOTIFICATION_ID, ANA, NotificationType.PAGO, "Pago", "Vence pronto", NOW);
        when(notifications.findById(NOTIFICATION_ID)).thenReturn(Optional.of(n));
        when(notifications.update(any(), any()))
                .thenAnswer(inv -> ((UnaryOperator<Notification>) inv.getArgument(1)).apply(n));

        assertThat(new MarkNotificationReadUseCase(notifications).execute(ANA, NOTIFICATION_ID).read()).isTrue();
    }

    @Test
    void unaAjenaOInexistenteResponde404SinCambiarNada() {
        Notification n = Notification.unread(NOTIFICATION_ID, ANA, NotificationType.PAGO, "Pago", "Vence pronto", NOW);
        UUID otro = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000d2");
        when(notifications.findById(NOTIFICATION_ID)).thenReturn(Optional.of(n));
        when(notifications.findById(otro)).thenReturn(Optional.empty());
        var useCase = new MarkNotificationReadUseCase(notifications);

        assertThatThrownBy(() -> useCase.execute(LUIS, NOTIFICATION_ID))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.code()).isEqualTo("NOTIFICACION_NO_ENCONTRADA"));
        assertThatThrownBy(() -> useCase.execute(ANA, otro)).isInstanceOf(NotFoundException.class);
        verify(notifications, never()).update(any(), any());
    }

    @Test
    void marcarTodasDevuelveCuantasEstabanSinLeer() {
        when(notifications.markAllRead(ANA)).thenReturn(3);

        assertThat(new MarkAllNotificationsReadUseCase(notifications).execute(ANA)).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void consultaYCambiaLasPreferenciasSoloEnLoEnviado() {
        when(prefs.get(ANA)).thenReturn(NotificationPrefs.defaults());
        when(prefs.update(any(), any())).thenAnswer(inv ->
                ((UnaryOperator<NotificationPrefs>) inv.getArgument(1)).apply(NotificationPrefs.defaults()));
        var useCases = new NotificationPrefsUseCases(prefs);

        assertThat(useCases.get(ANA)).isEqualTo(NotificationPrefs.defaults());
        NotificationPrefs changed = useCases.update(ANA, new PrefsChange(null, null, true, null, null, null, null));
        assertThat(changed.sms()).isTrue();
        assertThat(changed.push()).isTrue();
    }
}
