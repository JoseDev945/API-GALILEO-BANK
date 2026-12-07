package com.galileobank.movements.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.movements.domain.Movement;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.List;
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
    void siHayVariosEnElMismoInstanteElOrdenEsEstable() {
        Movement a = guardar(ANA, AHORROS, "a", "2026-12-06T10:00:00Z");
        Movement b = guardar(ANA, AHORROS, "b", "2026-12-06T10:00:00Z");

        List<Movement> first = repository.findByOwner(ANA, null);
        assertThat(first).containsExactlyInAnyOrder(a, b);
        assertThat(repository.findByOwner(ANA, null)).isEqualTo(first);
    }

    @Test
    void guardarDosVecesElMismoIdLoReemplaza() {
        Movement m = guardar(ANA, AHORROS, "original", "2026-12-06T10:00:00Z");
        repository.save(m);

        assertThat(repository.findByOwner(ANA, null)).hasSize(1);
    }
}
