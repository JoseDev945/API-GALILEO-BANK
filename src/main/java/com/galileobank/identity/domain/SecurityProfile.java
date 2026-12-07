package com.galileobank.identity.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Lo que el módulo recuerda de la seguridad de un cliente además de la contraseña: sus interruptores y cuándo
 * cambió la clave por última vez.
 *
 * @param passwordChangedAt cuándo cambió la clave desde la app; {@code null} si nunca (entonces vale la fecha de alta)
 */
public record SecurityProfile(SecuritySettings settings, Instant passwordChangedAt) {

    public SecurityProfile {
        Objects.requireNonNull(settings, "Los ajustes no pueden ser nulos");
    }

    /** Perfil de un cliente que nunca cambió nada. */
    public static SecurityProfile initial() {
        return new SecurityProfile(SecuritySettings.defaults(), null);
    }

    public SecurityProfile withSettings(SecurityChange change) {
        return new SecurityProfile(settings.with(change), passwordChangedAt);
    }

    public SecurityProfile passwordChangedAt(Instant when) {
        return new SecurityProfile(settings, Objects.requireNonNull(when, "La fecha no puede ser nula"));
    }
}
