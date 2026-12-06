package com.galileobank.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidV7GeneratorTest {

    private static final Instant AHORA = Instant.parse("2026-12-04T20:00:00Z");

    private final UuidV7Generator generador = new UuidV7Generator(Clock.fixed(AHORA, ZoneOffset.UTC));

    @Test
    void tieneVersion7YVarianteRfc() {
        UUID id = generador.next();

        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2);
    }

    @Test
    void llevaLaHoraEnLosPrimeros48Bits() {
        UUID id = generador.next();

        assertThat(id.getMostSignificantBits() >>> 16).isEqualTo(AHORA.toEpochMilli());
    }

    @Test
    void losIdsPosterioresOrdenanDespuesDeLosAnteriores() {
        // Es la razón de usar v7: los ids nuevos caen al final del índice.
        UUID antes = new UuidV7Generator(Clock.fixed(AHORA, ZoneOffset.UTC)).next();
        UUID despues = new UuidV7Generator(Clock.fixed(AHORA.plusMillis(1), ZoneOffset.UTC)).next();

        assertThat(despues.toString()).isGreaterThan(antes.toString());
    }

    @Test
    void noRepiteIdsAunConElRelojDetenido() {
        Set<UUID> ids = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            ids.add(generador.next());
        }

        assertThat(ids).hasSize(10_000);
    }
}
