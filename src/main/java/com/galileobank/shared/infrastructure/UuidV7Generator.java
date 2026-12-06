package com.galileobank.shared.infrastructure;

import com.galileobank.shared.domain.IdGenerator;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Genera UUID versión 7 (RFC 9562): los 48 bits altos son la hora en milisegundos y el
 * resto es aleatorio.
 *
 * <p><b>Por qué v7 y no v4 (aleatorio puro):</b> los ids nuevos quedan siempre "al final"
 * del índice de la base de datos, lo que evita la fragmentación que provocan los UUID
 * aleatorios en tablas grandes (cuentas, movimientos). Además no revelan nada sensible
 * más allá de la hora de creación.
 *
 * <p><b>Aviso para la base de datos (SQL Server):</b> el tipo {@code UNIQUEIDENTIFIER} de SQL
 * Server ordena los bytes de forma distinta a la estándar, así que perdería esta ventaja.
 * Guardar el id como {@code BINARY(16)} (o {@code CHAR(36)} en minúsculas) conserva el orden.
 */
@Component
public class UuidV7Generator implements IdGenerator {

    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public UuidV7Generator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public UUID next() {
        long millis = clock.millis();
        long randomA = random.nextLong();
        long randomB = random.nextLong();

        // Bits altos: [48 bits de hora][4 bits de versión = 7][12 bits aleatorios]
        long high = (millis << 16) | 0x7000L | (randomA & 0x0FFFL);
        // Bits bajos: [2 bits de variante = 10][62 bits aleatorios]
        long low = (randomB & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(high, low);
    }
}
