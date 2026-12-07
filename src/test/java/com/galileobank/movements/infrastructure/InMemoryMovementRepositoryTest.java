package com.galileobank.movements.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.movements.domain.Movement;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryMovementRepositoryTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final UUID AHORROS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
    private static final UUID CORRIENTE = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a2");

    private final InMemoryMovementRepository repository = new InMemoryMovementRepository();

    private Movement guardar(UUID owner, UUID account, String title, String at) {
        Movement m = new Movement(UUID.randomUUID(), owner, account, title, "Débito", Money.of("-1"), Instant.parse(at));
        repository.save(m);
        return m;
    }

    @Test
    void devuelveSoloLosMovimientosDelClienteDelMasRecienteAlMasAntiguo() {
        Movement viejo = guardar(ANA, AHORROS, "viejo", "2026-12-01T10:00:00Z");
        Movement nuevo = guardar(ANA, AHORROS, "nuevo", "2026-12-06T10:00:00Z");
        Movement medio = guardar(ANA, CORRIENTE, "medio", "2026-12-03T10:00:00Z");
        guardar(LUIS, AHORROS, "de otro cliente", "2026-12-05T10:00:00Z");

        assertThat(repository.findByOwner(ANA, null)).containsExactly(nuevo, medio, viejo);
    }

    @Test
    void limitaPorCuentaYUnaCuentaAjenaNoDevuelveNada() {
        Movement deAhorros = guardar(ANA, AHORROS, "ahorros", "2026-12-01T10:00:00Z");
        guardar(ANA, CORRIENTE, "corriente", "2026-12-02T10:00:00Z");

        assertThat(repository.findByOwner(ANA, AHORROS)).containsExactly(deAhorros);
        assertThat(repository.findByOwner(LUIS, AHORROS)).isEmpty();
        assertThat(repository.findByOwner(ANA, UUID.randomUUID())).isEmpty();
    }

    @Test
    void siHayVariosEnElMismoInstanteElUltimoAsentadoVaPrimero() {
        // Se repite muchas veces: los ids son aleatorios, así que un desempate por id fallaría al azar.
        for (int i = 0; i < 200; i++) {
            InMemoryMovementRepository fresh = new InMemoryMovementRepository();
            Movement a = movimiento("a");
            Movement b = movimiento("b");
            Movement c = movimiento("c");
            fresh.save(a);
            fresh.save(b);
            fresh.save(c);

            assertThat(fresh.findByOwner(ANA, null)).containsExactly(c, b, a);
        }
    }

    @Test
    void guardarDeNuevoUnMovimientoNoLoCambiaDeLugar() {
        Movement a = movimiento("a");
        Movement b = movimiento("b");
        repository.save(a);
        repository.save(b);
        repository.save(a);

        assertThat(repository.findByOwner(ANA, null)).containsExactly(b, a);
    }

    private static Movement movimiento(String title) {
        return new Movement(UUID.randomUUID(), ANA, AHORROS, title, "Débito", Money.of("-1"),
                Instant.parse("2026-12-06T10:00:00Z"));
    }

    @Test
    void guardarDosVecesElMismoIdLoReemplaza() {
        Movement m = guardar(ANA, AHORROS, "original", "2026-12-06T10:00:00Z");
        repository.save(m);

        assertThat(repository.findByOwner(ANA, null)).hasSize(1);
    }
}
