package com.galileobank.payments.infrastructure;

import com.galileobank.payments.application.PaymentReminderPolicy;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Recordatorio de pagos por vencer ({@code galileo.payments.reminders.*}). Sin configurar: se activa, avisa con
 * 3 días de anticipación, y el día es el de Panamá. La frecuencia ({@code interval}, 1 hora) y la espera inicial
 * ({@code initial-delay}, 1 minuto) las lee directo el proceso periódico.
 */
@ConfigurationProperties("galileo.payments.reminders")
class PaymentRemindersProperties {

    private boolean enabled = true;
    private int daysBefore = 3;
    private String zone = "America/Panama";

    PaymentReminderPolicy toPolicy() {
        return new PaymentReminderPolicy(daysBefore, ZoneId.of(zone));
    }

    boolean isEnabled() {
        return enabled;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    int getDaysBefore() {
        return daysBefore;
    }

    void setDaysBefore(int daysBefore) {
        this.daysBefore = daysBefore;
    }

    String getZone() {
        return zone;
    }

    void setZone(String zone) {
        this.zone = zone;
    }
}
