package com.galileobank.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.identity.application.LoginAttemptPolicy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InMemoryLoginAttemptLimiterTest {

    private static final Instant T0 = Instant.parse("2026-12-05T10:00:00Z");
    private static final LoginAttemptPolicy POLICY = new LoginAttemptPolicy(3, Duration.ofMinutes(10));

    /** Reloj que se mueve a mano para probar la ventana sin esperar. */
    private static final class RelojManual extends Clock {
        private Instant ahora = T0;

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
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

    private RelojManual reloj;
    private InMemoryLoginAttemptLimiter limiter;

    @BeforeEach
    void preparar() {
        reloj = new RelojManual();
        limiter = new InMemoryLoginAttemptLimiter(POLICY, reloj);
    }

    @Test
    void permiteElMaximoDeIntentosYBloqueaElSiguiente() {
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.registerAttempt("ana")).as("intento " + (i + 1)).isEmpty();
        }

        assertThat(limiter.registerAttempt("ana")).contains(Duration.ofMinutes(10));
    }

    @Test
    void laEsperaRestanteBajaConElTiempoYLosIntentosBloqueadosNoLaAlargan() {
        for (int i = 0; i < 3; i++) {
            limiter.registerAttempt("ana");
        }
        reloj.avanzar(Duration.ofMinutes(4));

        assertThat(limiter.registerAttempt("ana")).contains(Duration.ofMinutes(6));
        reloj.avanzar(Duration.ofMinutes(1));
        assertThat(limiter.registerAttempt("ana")).contains(Duration.ofMinutes(5));
    }

    @Test
    void alTerminarLaVentanaSeVuelveAPoderIntentar() {
        for (int i = 0; i < 4; i++) {
            limiter.registerAttempt("ana");
        }
        reloj.avanzar(Duration.ofMinutes(10));

        assertThat(limiter.registerAttempt("ana")).isEmpty();
    }

    @Test
    void unInicioDeSesionCorrectoReiniciaElContador() {
        limiter.registerAttempt("ana");
        limiter.registerAttempt("ana");
        limiter.reset("ana");

        for (int i = 0; i < 3; i++) {
            assertThat(limiter.registerAttempt("ana")).isEmpty();
        }
    }

    @Test
    void cadaUsuarioTieneSuPropioContador() {
        for (int i = 0; i < 4; i++) {
            limiter.registerAttempt("ana");
        }

        assertThat(limiter.registerAttempt("beto")).isEmpty();
    }

    @Test
    void usuariosInexistentesSeLimitanIgualQueLosReales() {
        // No hay forma de distinguir por el límite si el usuario existe: el contador no consulta usuarios.
        for (int i = 0; i < 3; i++) {
            limiter.registerAttempt("fantasma.inexistente");
        }

        assertThat(limiter.registerAttempt("fantasma.inexistente")).isPresent();
    }

    @Test
    void lasMayusculasNoPermitenEvadirElLimite() {
        for (int i = 0; i < 3; i++) {
            limiter.registerAttempt("Ana");
        }

        assertThat(limiter.registerAttempt("ANA")).isPresent();
        assertThat(limiter.registerAttempt(" ana ")).isPresent();
    }

    @Test
    @SuppressWarnings("resource") // el pool se apaga con shutdownNow() en el finally
    void conPeticionesSimultaneasNuncaPasanMasDelMaximo() throws Exception {
        int hilos = 64;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        AtomicInteger permitidos = new AtomicInteger();
        try {
            var tareas = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < hilos; i++) {
                tareas.add(pool.submit(() -> {
                    salida.await();
                    if (limiter.registerAttempt("ana").isEmpty()) {
                        permitidos.incrementAndGet();
                    }
                    return null;
                }));
            }
            salida.countDown();
            for (var t : tareas) {
                t.get();
            }
        } finally {
            pool.shutdownNow();
        }

        // Se cuenta el intento antes de comprobar la clave, así que la fuerza bruta en paralelo no se cuela.
        assertThat(permitidos.get()).isEqualTo(3);
    }

    @Test
    void laMemoriaNoCreceSinLimiteConUsuariosAleatorios() {
        for (int i = 0; i <= InMemoryLoginAttemptLimiter.MAX_TRACKED_USERNAMES; i++) {
            limiter.registerAttempt("u" + i);
        }
        reloj.avanzar(Duration.ofMinutes(11)); // todas las ventanas vencieron

        limiter.registerAttempt("nuevo");

        assertThat(limiter.trackedUsernames()).isEqualTo(1);
    }

    @Test
    void laPoliticaExigeValoresPositivos() {
        assertThatThrownBy(() -> new LoginAttemptPolicy(0, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginAttemptPolicy(3, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
