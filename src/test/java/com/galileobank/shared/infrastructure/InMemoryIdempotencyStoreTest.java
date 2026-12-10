package com.galileobank.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.shared.domain.IdempotencyStore.Begin;
import com.galileobank.shared.domain.IdempotencyStore.StoredResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InMemoryIdempotencyStoreTest {

    private static final StoredResponse RESPUESTA = new StoredResponse(201, "application/json", "{\"id\":1}");

    /** Reloj que se puede adelantar, para probar el vencimiento sin esperar. */
    private static final class RelojAdelantable extends Clock {

        private Instant ahora = Instant.parse("2026-12-10T15:00:00Z");

        void adelantar(Duration tiempo) {
            ahora = ahora.plus(tiempo);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    private final RelojAdelantable reloj = new RelojAdelantable();
    private final InMemoryIdempotencyStore store = new InMemoryIdempotencyStore(reloj, Duration.ofHours(24));

    @Test
    void laPrimeraVezArrancaYMientrasTantoLaSegundaVeQueSigueEnCurso() {
        assertThat(store.begin("ana|clave-1", "huella")).isInstanceOf(Begin.Started.class);
        assertThat(store.begin("ana|clave-1", "huella")).isInstanceOf(Begin.InProgress.class);
    }

    @Test
    void unaVezCompletadaElReintentoRecibeLaMismaRespuesta() {
        store.begin("ana|clave-1", "huella");
        store.complete("ana|clave-1", RESPUESTA);

        assertThat(store.begin("ana|clave-1", "huella")).isEqualTo(new Begin.Replay(RESPUESTA));
    }

    @Test
    void laMismaClaveConOtraSolicitudEsUnConflicto() {
        store.begin("ana|clave-1", "huella-A");
        store.complete("ana|clave-1", RESPUESTA);

        assertThat(store.begin("ana|clave-1", "huella-B")).isInstanceOf(Begin.Mismatch.class);
        // Tampoco se pisa mientras sigue en curso.
        store.begin("ana|clave-2", "huella-A");
        assertThat(store.begin("ana|clave-2", "huella-B")).isInstanceOf(Begin.Mismatch.class);
    }

    @Test
    void liberarLaClavePermiteReintentarComoSiNuncaSeHubieraUsado() {
        store.begin("ana|clave-1", "huella");
        store.release("ana|clave-1");

        assertThat(store.begin("ana|clave-1", "otra-huella")).isInstanceOf(Begin.Started.class);
    }

    @Test
    void cadaClienteTieneSusPropiasClaves() {
        store.begin("ana|clave-1", "huella");
        store.complete("ana|clave-1", RESPUESTA);

        assertThat(store.begin("luis|clave-1", "huella")).isInstanceOf(Begin.Started.class);
    }

    @Test
    void lasClavesVencenALas24Horas() {
        store.begin("ana|clave-1", "huella");
        store.complete("ana|clave-1", RESPUESTA);

        reloj.adelantar(Duration.ofHours(23));
        assertThat(store.begin("ana|clave-1", "huella")).isInstanceOf(Begin.Replay.class);

        reloj.adelantar(Duration.ofHours(25)); // el reintento anterior renovó el plazo; esto lo supera
        assertThat(store.begin("ana|clave-1", "huella")).isInstanceOf(Begin.Started.class);
    }

    @Test
    void completarUnaClaveLiberadaNoLaRevive() {
        store.begin("ana|clave-1", "huella");
        store.release("ana|clave-1");

        store.complete("ana|clave-1", RESPUESTA);

        assertThat(store.begin("ana|clave-1", "huella")).isInstanceOf(Begin.Started.class);
    }

    @Test
    void conMuchasPeticionesSimultaneasConLaMismaClaveSoloUnaArranca() throws Exception {
        int hilos = 16;
        AtomicInteger arrancaron = new AtomicInteger();
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        try {
            var tareas = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < hilos; i++) {
                tareas.add(pool.submit(() -> {
                    salida.await();
                    if (store.begin("ana|carrera", "huella") instanceof Begin.Started) {
                        arrancaron.incrementAndGet();
                    }
                    return null;
                }));
            }
            salida.countDown();
            for (var tarea : tareas) {
                tarea.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(arrancaron).hasValue(1);
    }

    @Test
    void laLimpiezaPeriodicaQuitaLasClavesVencidasSinTocarLasVigentes() {
        store.begin("ana|vieja", "h");
        store.complete("ana|vieja", RESPUESTA);
        reloj.adelantar(Duration.ofHours(30));
        store.begin("ana|vigente", "h");

        for (int i = 0; i < 300; i++) { // más de las 256 llamadas que disparan la limpieza
            store.begin("luis|clave-" + i, "h");
        }

        assertThat(store.begin("ana|vigente", "h")).isInstanceOf(Begin.InProgress.class);
        assertThat(store.begin("ana|vieja", "h")).isInstanceOf(Begin.Started.class);
    }
}
