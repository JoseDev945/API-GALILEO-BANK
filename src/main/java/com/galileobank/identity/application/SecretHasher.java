package com.galileobank.identity.application;

/**
 * Puerto de salida: cifrado irreversible de secretos (contraseñas y códigos de verificación).
 * Así la capa de aplicación no depende de ningún algoritmo ni librería concretos.
 */
public interface SecretHasher {

    String hash(String raw);

    boolean matches(String raw, String hash);
}
