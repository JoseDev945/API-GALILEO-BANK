package com.galileobank.identity.domain;

/**
 * Preferencias de seguridad que el cliente enciende o apaga desde la pantalla «Seguridad».
 *
 * <p><b>Alcance actual:</b> solo se guardan. {@code biometria} es una decisión del teléfono (la API no ve la huella);
 * {@code dosPasos} todavía <b>no</b> se exige al iniciar sesión (necesita un segundo canal, p. ej. un código por
 * correo); {@code alertasAcceso} la usa el aviso de inicio de sesión cuando existe.
 */
public record SecuritySettings(boolean biometria, boolean dosPasos, boolean alertasAcceso) {

    /** Lo que ve un cliente que nunca tocó nada: huella y alertas encendidas, dos pasos apagado. */
    public static SecuritySettings defaults() {
        return new SecuritySettings(true, false, true);
    }

    /** Copia con solo los interruptores que vienen informados en el cambio. */
    public SecuritySettings with(SecurityChange change) {
        return new SecuritySettings(
                change.biometria() != null ? change.biometria() : biometria,
                change.dosPasos() != null ? change.dosPasos() : dosPasos,
                change.alertasAcceso() != null ? change.alertasAcceso() : alertasAcceso);
    }
}
