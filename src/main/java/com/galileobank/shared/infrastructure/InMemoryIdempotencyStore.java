package com.galileobank.shared.infrastructure;

import com.galileobank.shared.domain.IdempotencyStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Idempotencia en memoria, solo para desarrollo (ver {@link IdempotencyStore}). Las claves vencen a las 24 h
 * ({@code galileo.idempotency.ttl}): suficiente para un reintento, y evita que el mapa crezca sin límite.
 */
@Component
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryIdempotencyStore implements IdempotencyStore {

    private record Entry(String fingerprint, StoredResponse response, Instant expiresAt) {
    }

    private static final int PURGE_EVERY = 256;

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Duration ttl;
    private int calls;

    InMemoryIdempotencyStore(Clock clock, @Value("${galileo.idempotency.ttl:PT24H}") Duration ttl) {
        this.clock = clock;
        this.ttl = ttl;
    }

    @Override
    public Begin begin(String scope, String fingerprint) {
        Instant now = clock.instant();
        purgeSometimes(now);
        Begin[] outcome = new Begin[1];
        entries.compute(scope, (key, current) -> {
            if (current == null || !current.expiresAt().isAfter(now)) {
                outcome[0] = new Begin.Started();
                return new Entry(fingerprint, null, now.plus(ttl));
            }
            if (!current.fingerprint().equals(fingerprint)) {
                outcome[0] = new Begin.Mismatch();
            } else if (current.response() == null) {
                outcome[0] = new Begin.InProgress();
            } else {
                outcome[0] = new Begin.Replay(current.response());
            }
            return current;
        });
        return outcome[0];
    }

    @Override
    public void complete(String scope, StoredResponse response) {
        entries.computeIfPresent(scope, (key, current) ->
                new Entry(current.fingerprint(), response, clock.instant().plus(ttl)));
    }

    @Override
    public void release(String scope) {
        entries.remove(scope);
    }

    private synchronized void purgeSometimes(Instant now) {
        if (++calls % PURGE_EVERY == 0) {
            entries.values().removeIf(e -> !e.expiresAt().isAfter(now));
        }
    }
}
