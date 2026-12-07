package com.galileobank.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.identity.domain.DeviceInfo;
import com.galileobank.identity.domain.Session;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InMemorySessionRepositoryTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final Instant T0 = Instant.parse("2026-12-06T10:00:00Z");

    private final InMemorySessionRepository repository = new InMemorySessionRepository();

    private Session guardada(UUID owner, Instant lastSeen, Instant expira) {
        Session s = Session.open(UUID.randomUUID(), owner, DeviceInfo.UNKNOWN, T0, expira).seenAt(lastSeen);
        repository.save(s);
        return s;
    }

    @Test
    void guardaYBuscaPorIdYPorCliente() {
        Session deAna = guardada(ANA, T0, T0.plusSeconds(3600));
        Session otraDeAna = guardada(ANA, T0, T0.plusSeconds(3600));
        guardada(LUIS, T0, T0.plusSeconds(3600));

        assertThat(repository.findById(deAna.id())).contains(deAna);
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
        assertThat(repository.findByUser(ANA)).containsExactlyInAnyOrder(deAna, otraDeAna);
    }

    @Test
    void cerrarExigeSerDelClienteYUnaAjenaQuedaIntacta() {
        Session deAna = guardada(ANA, T0, T0.plusSeconds(3600));

        assertThat(repository.removeByIdAndUser(deAna.id(), LUIS)).isEmpty();
        assertThat(repository.findById(deAna.id())).isPresent();
        assertThat(repository.removeByIdAndUser(deAna.id(), ANA)).contains(deAna);
        assertThat(repository.findById(deAna.id())).isEmpty();
        assertThat(repository.removeByIdAndUser(deAna.id(), ANA)).isEmpty(); // ya cerrada
    }

    @Test
    void removeAllExceptCierraLasDemasDelClienteYCuentaCuantas() {
        Session actual = guardada(ANA, T0, T0.plusSeconds(3600));
        guardada(ANA, T0, T0.plusSeconds(3600));
        guardada(ANA, T0, T0.plusSeconds(3600));
        Session deLuis = guardada(LUIS, T0, T0.plusSeconds(3600));

        assertThat(repository.removeAllExcept(ANA, actual.id())).isEqualTo(2);

        assertThat(repository.findByUser(ANA)).containsExactly(actual);
        assertThat(repository.findById(deLuis.id())).isPresent();
        assertThat(repository.removeAllExcept(ANA, actual.id())).isZero();
    }

    @Test
    void touchAnotaActividadPeroNuncaResucitaUnaSesionCerrada() {
        Session s = guardada(ANA, T0, T0.plusSeconds(3600));

        repository.touch(s.id(), T0.plusSeconds(120));
        assertThat(repository.findById(s.id()).orElseThrow().lastSeenAt()).isEqualTo(T0.plusSeconds(120));

        repository.removeByIdAndUser(s.id(), ANA);
        repository.touch(s.id(), T0.plusSeconds(240));
        assertThat(repository.findById(s.id())).isEmpty();
    }

    @Test
    void podaQuitaLasVencidasYLuegoDejaLasMasRecientes() {
        Instant ahora = T0.plusSeconds(1000);
        Session vencida = guardada(ANA, T0.plusSeconds(900), T0.plusSeconds(500));
        Session vieja = guardada(ANA, T0.plusSeconds(100), T0.plusSeconds(5000));
        Session media = guardada(ANA, T0.plusSeconds(500), T0.plusSeconds(5000));
        Session reciente = guardada(ANA, T0.plusSeconds(900), T0.plusSeconds(5000));
        Session deLuis = guardada(LUIS, T0, T0.plusSeconds(500));

        repository.prune(ANA, ahora, 2);

        assertThat(repository.findById(vencida.id())).isEmpty();
        assertThat(repository.findById(vieja.id())).isEmpty();
        assertThat(repository.findByUser(ANA)).containsExactlyInAnyOrder(media, reciente);
        assertThat(repository.findById(deLuis.id())).isPresent(); // la poda es por cliente
    }

    @Test
    void dosCierresSimultaneosDeLaMismaSesionSoloUnoLaCierra() throws Exception {
        for (int vuelta = 0; vuelta < 200; vuelta++) {
            InMemorySessionRepository repo = new InMemorySessionRepository();
            Session s = Session.open(UUID.randomUUID(), ANA, DeviceInfo.UNKNOWN, T0, T0.plusSeconds(60));
            repo.save(s);
            AtomicInteger cerradas = new AtomicInteger();
            CountDownLatch salida = new CountDownLatch(1);

            try (var pool = Executors.newFixedThreadPool(4)) {
                for (int i = 0; i < 4; i++) {
                    pool.submit(() -> {
                        salida.await();
                        if (repo.removeByIdAndUser(s.id(), ANA).isPresent()) {
                            cerradas.incrementAndGet();
                        }
                        return null;
                    });
                }
                salida.countDown();
            }

            assertThat(cerradas.get()).as("vuelta %d", vuelta).isEqualTo(1);
        }
    }
}
