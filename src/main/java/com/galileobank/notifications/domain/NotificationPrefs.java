package com.galileobank.notifications.domain;

/**
 * Preferencias de notificación del cliente: por qué <b>canal</b> (push, correo, SMS) y de qué <b>categorías</b>
 * quiere enterarse.
 *
 * <p>Las categorías apagadas no generan avisos nuevos en la bandeja. Los canales se guardan, pero el envío real
 * por push, correo o SMS depende de proveedores externos que todavía no existen.
 */
public record NotificationPrefs(
        boolean push, boolean email, boolean sms, boolean movements, boolean payments, boolean security,
        boolean promotions) {

    /** Lo que ve un cliente que nunca las tocó: todo prendido salvo SMS y promociones (que cuestan o molestan). */
    public static NotificationPrefs defaults() {
        return new NotificationPrefs(true, true, false, true, true, true, false);
    }

    public NotificationPrefs with(PrefsChange change) {
        return new NotificationPrefs(
                change.push() == null ? push : change.push(),
                change.email() == null ? email : change.email(),
                change.sms() == null ? sms : change.sms(),
                change.movements() == null ? movements : change.movements(),
                change.payments() == null ? payments : change.payments(),
                change.security() == null ? security : change.security(),
                change.promotions() == null ? promotions : change.promotions());
    }

    /** ¿Quiere el cliente enterarse de esta categoría? */
    public boolean allows(NotificationType type) {
        return switch (type) {
            case MOVIMIENTO -> movements;
            case PAGO -> payments;
            case SEGURIDAD -> security;
            case PROMO -> promotions;
        };
    }
}
