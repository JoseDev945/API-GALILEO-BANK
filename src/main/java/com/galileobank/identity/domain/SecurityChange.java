package com.galileobank.identity.domain;

/** Interruptores de seguridad a cambiar; {@code null} significa «no tocar». */
public record SecurityChange(Boolean biometria, Boolean dosPasos, Boolean alertasAcceso) {
}
