package com.galileobank.notifications.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationsDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private static Notification unread(String title, String detail) {
        return Notification.unread(UUID.randomUUID(), UUID.randomUUID(), NotificationType.MOVIMIENTO, title, detail, NOW);
    }

    @Test
    void unaNotificacionNuevaNaceSinLeerYMarcarlaLaLeeSinTocarLaOriginal() {
        Notification original = unread("  Dinero recibido ", " Salario · +$1,250.00 ");

        Notification read = original.markRead();

        assertThat(original.read()).isFalse();
        assertThat(read.read()).isTrue();
        assertThat(read.id()).isEqualTo(original.id());
        assertThat(read.title()).isEqualTo("Dinero recibido");
        assertThat(read.detail()).isEqualTo("Salario · +$1,250.00");
        assertThat(read.markRead()).isSameAs(read); // marcar dos veces no cambia nada
    }

    @Test
    void rechazaTituloODetalleVaciosYDatosNulos() {
        assertThatThrownBy(() -> unread(" ", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> unread(null, "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> unread("x", "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> unread("x", null)).isInstanceOf(IllegalArgumentException.class);
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> Notification.unread(null, id, NotificationType.PAGO, "x", "y", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Notification.unread(id, null, NotificationType.PAGO, "x", "y", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Notification.unread(id, id, null, "x", "y", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Notification.unread(id, id, NotificationType.PAGO, "x", "y", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void elCodigoDelTipoEsElDelFront() {
        assertThat(NotificationType.MOVIMIENTO.code()).isEqualTo("movimiento");
        assertThat(NotificationType.PAGO.code()).isEqualTo("pago");
        assertThat(NotificationType.SEGURIDAD.code()).isEqualTo("seguridad");
        assertThat(NotificationType.PROMO.code()).isEqualTo("promo");
    }

    @Test
    void lasPreferenciasPredeterminadasApaganSmsYPromociones() {
        NotificationPrefs defaults = NotificationPrefs.defaults();

        assertThat(defaults.push()).isTrue();
        assertThat(defaults.email()).isTrue();
        assertThat(defaults.sms()).isFalse();
        assertThat(defaults.allows(NotificationType.MOVIMIENTO)).isTrue();
        assertThat(defaults.allows(NotificationType.PAGO)).isTrue();
        assertThat(defaults.allows(NotificationType.SEGURIDAD)).isTrue();
        assertThat(defaults.allows(NotificationType.PROMO)).isFalse();
    }

    @Test
    void withCambiaSoloLoQueSeEnvia() {
        NotificationPrefs changed = NotificationPrefs.defaults()
                .with(new PrefsChange(false, null, true, false, null, null, true));

        assertThat(changed.push()).isFalse();
        assertThat(changed.email()).isTrue(); // no se envió: queda
        assertThat(changed.sms()).isTrue();
        assertThat(changed.movements()).isFalse();
        assertThat(changed.payments()).isTrue();
        assertThat(changed.security()).isTrue();
        assertThat(changed.promotions()).isTrue();
        assertThat(changed.allows(NotificationType.MOVIMIENTO)).isFalse();
        assertThat(changed.allows(NotificationType.PROMO)).isTrue();
        assertThat(NotificationPrefs.defaults().with(new PrefsChange(null, false, null, null, false, false, null)))
                .isEqualTo(new NotificationPrefs(true, false, false, true, false, false, false));
    }
}
