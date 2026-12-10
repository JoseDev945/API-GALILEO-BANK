package com.galileobank.shared.web;

import java.util.UUID;

/**
 * Color del círculo con las iniciales (el {@code Tone} del front). Se deduce del id para que una persona tenga
 * siempre el mismo color, en todas las pantallas y de un día a otro, sin guardar nada.
 */
public final class AvatarTone {

    private static final String[] TONES = {"blue", "gold", "green", "navy"};

    private AvatarTone() {
    }

    public static String of(UUID id) {
        return TONES[Math.floorMod(id.hashCode(), TONES.length)];
    }
}
