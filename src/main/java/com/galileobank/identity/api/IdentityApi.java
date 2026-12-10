package com.galileobank.identity.api;

import java.util.UUID;

/**
 * API publicada del módulo de identidad: lo único que otros módulos (tarjetas…) pueden usar de
 * {@code identity}. Devuelve datos mínimos ya formateados, nunca el usuario ni sus datos personales completos,
 * así que identidad puede cambiar su modelo interno (o separarse como servicio) sin afectar a los consumidores.
 */
public interface IdentityApi {

    /** El nombre tal como va impreso en una tarjeta ({@code ANA MORALES}). */
    String holderNameOf(UUID userId);
}
