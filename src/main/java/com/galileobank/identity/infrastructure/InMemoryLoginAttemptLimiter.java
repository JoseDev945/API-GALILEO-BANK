package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.LoginAttemptLimiter;
import com.galileobank.identity.application.LoginAttemptPolicy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Adaptador <b>en memoria</b> del límite de intentos de login (se pierde al reiniciar y no se comparte
 * entre instancias; con varias réplicas habrá que sustituirlo por uno compartido, p. ej. en la base
 * de datos o en un caché, detrás del mismo puerto).
 *
 * <p>Ventana fija por usuario: el primer intento abre una ventana de {@code policy.window()} y dentro
 * de ella se permiten {@code policy.maxAttempts()} intentos. Cada actualización se hace dentro de
 * {@link Map#compute}, que es atómico por clave, así que no hay carreras entre peticiones paralelas.
 *
 * <p>Compromiso conocido: limitar por usuario permite que un atacante bloquee temporalmente a una
 * víctima gastando sus intentos. Se acepta porque la alternativa (no limitar) deja la fuerza bruta
 * libre; el límite por IP/cliente corresponde a la puerta de entrada (proxy/WAF) y lo define el dueño.
 */
class InMemoryLoginAttemptLimiter implements LoginAttemptLimiter {

    /**
     * Tope de usuarios distintos recordados antes de limpiar ventanas vencidas. Evita que alguien llene la
     * memoria probando millones de usuarios inventados.
     */
    static final int MAX_TRACKED_USERNAMES = 10_000;

    private record Window(Instant start, int attempts) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final LoginAttemptPolicy policy;
    private final Clock clock;

    InMemoryLoginAttemptLimiter(LoginAttemptPolicy policy, Clock clock) {
        this.policy = policy;
        this.clock = clock;
    }

    @Override
    public Optional<Duration> registerAttempt(String username) {
        Instant now = clock.instant();
        purgeExpiredIfTooMany(now);
        AtomicReference<Duration> wait = new AtomicReference<>();

        windows.compute(keyOf(username), (key, current) -> {
            Window window = current == null || isExpired(current, now) ? new Window(now, 0) : current;
            if (window.attempts() >= policy.maxAttempts()) {
                // Bloqueado: el intento rechazado no alarga la espera ni se cuenta.
                wait.set(Duration.between(now, window.start().plus(policy.window())));
                return window;
            }
            return new Window(window.start(), window.attempts() + 1);
        });
        return Optional.ofNullable(wait.get());
    }

    @Override
    public void reset(String username) {
        windows.remove(keyOf(username));
    }

    /** Cuántos usuarios se están recordando (para pruebas). */
    int trackedUsernames() {
        return windows.size();
    }

    private boolean isExpired(Window window, Instant now) {
        return !now.isBefore(window.start().plus(policy.window()));
    }

    private void purgeExpiredIfTooMany(Instant now) {
        if (windows.size() > MAX_TRACKED_USERNAMES) {
            windows.values().removeIf(window -> isExpired(window, now));
        }
    }

    /** El login no distingue mayúsculas, así que cambiar la capitalización no debe dar intentos nuevos. */
    private static String keyOf(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
