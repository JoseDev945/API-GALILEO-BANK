package com.galileobank.identity.application;

/**
 * Resultado de enviar un código: lo que el front necesita para armar la pantalla "Confirma tu correo".
 *
 * @param maskedEmail      correo ofuscado al que se envió el código
 * @param expiresInSeconds segundos de vida del código
 * @param resendInSeconds  segundos que debe esperar antes de pedir un reenvío
 */
public record CodeDispatch(String maskedEmail, long expiresInSeconds, long resendInSeconds) {
}
