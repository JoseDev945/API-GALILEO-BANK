package com.galileobank.identity.application;

import java.time.Duration;
import java.util.Optional;

/**
 * Puerto que limita los intentos de inicio de sesión por nombre de usuario (defensa contra fuerza
 * bruta de contraseñas).
 *
 * <p>Reglas que toda implementación debe cumplir:
 * <ul>
 *   <li>Se cuenta el intento <b>antes</b> de comprobar la clave y de forma atómica: así varias
 *       peticiones en paralelo no pueden colarse por encima del máximo.</li>
 *   <li>El contador no depende de que el usuario exista: un usuario inventado se bloquea igual que
 *       uno real, para que el bloqueo no sirva para averiguar qué usuarios existen.</li>
 *   <li>Un inicio de sesión correcto reinicia el contador de ese usuario.</li>
 * </ul>
 */
public interface LoginAttemptLimiter {

    /**
     * Cuenta un intento de inicio de sesión del usuario.
     *
     * @return vacío si puede seguir; si ya superó el máximo, cuánto debe esperar para volver a intentar
     */
    Optional<Duration> registerAttempt(String username);

    /** Olvida los intentos del usuario (se llama tras un inicio de sesión correcto). */
    void reset(String username);
}
