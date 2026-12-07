package com.galileobank.identity.infrastructure;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.EstadoCivil;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.Sexo;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.VerificationCode;
import com.galileobank.shared.domain.ConflictException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InMemoryRepositoriesTest {

    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final InMemoryVerificationCodeRepository codes = new InMemoryVerificationCodeRepository();

    @Test
    void encuentraUnaCuentaGuardadaPorUsuarioCorreoYDocumento() {
        users.save(User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW));

        assertThat(users.existsByUsername("ana.morales")).isTrue();
        assertThat(users.existsByEmail(new Email("ANA.MORALES@correo.com"))).isTrue();
        assertThat(users.existsByDocument(TipoDocumento.CEDULA, "8-812-1904")).isTrue();
    }

    @Test
    void buscaUnaCuentaPorId() {
        User guardada = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW);
        users.save(guardada);

        assertThat(users.findById(guardada.id())).contains(guardada);
        assertThat(users.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void buscaUnaCuentaPorNombreDeUsuario() {
        User guardada = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW);
        users.save(guardada);

        assertThat(users.findByUsername("ana.morales")).contains(guardada);
        assertThat(users.findByUsername("otro")).isEmpty();
    }

    @Test
    void noEncuentraLoQueNoSeGuardo() {
        users.save(User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW));

        assertThat(users.existsByUsername("otro")).isFalse();
        assertThat(users.existsByEmail(new Email("otro@correo.com"))).isFalse();
        // Mismo número pero otro tipo de documento no es el mismo documento.
        assertThat(users.existsByDocument(TipoDocumento.PASAPORTE, "8-812-1904")).isFalse();
    }

    @Test
    void unCodigoNuevoReemplazaAlAnteriorDelMismoCorreo() {
        Email correo = new Email("ana.morales@correo.com");
        codes.save(VerificationCode.issue(correo, "viejo", NOW, Duration.ofMinutes(10)));
        codes.save(VerificationCode.issue(correo, "nuevo", NOW.plusSeconds(90), Duration.ofMinutes(10)));

        assertThat(codes.findByEmail(correo)).get().extracting(VerificationCode::codeHash).isEqualTo("nuevo");
    }

    @Test
    void sinCodigoGuardadoNoHayNada() {
        assertThat(codes.findByEmail(new Email("nadie@correo.com"))).isEmpty();
    }

    @Test
    void eliminarUnCodigoLoDejaSinEfectoYNoFallaSiNoExiste() {
        Email correo = new Email("ana.morales@correo.com");
        codes.save(VerificationCode.issue(correo, "hash", NOW, Duration.ofMinutes(10)));

        codes.delete(correo);
        codes.delete(correo);

        assertThat(codes.findByEmail(correo)).isEmpty();
    }

    /** Cuenta con usuario, correo y documento a elección, para armar solapamientos parciales. */
    private static User cuenta(String usuario, String correo, String documento) {
        PersonalData personal = new PersonalData("Ana", "Morales", TipoDocumento.CEDULA, documento,
                LocalDate.of(1992, 3, 14), Sexo.FEMENINO, "Panameña", EstadoCivil.SOLTERO, "Contadora");
        ContactData contacto = new ContactData(new Email(correo), "+507", "6123-4567", "Panamá", "San Miguelito", "Calle 50");
        return User.register(UUID.randomUUID(), usuario, "hash", personal, contacto, NOW);
    }

    @Test
    void addGuardaLaCuentaNuevaYRechazaUsuarioCorreoODocumentoRepetidos() {
        users.add(cuenta("ana", "ana@correo.com", "8-1-1"));

        assertThatThrownBy(() -> users.add(cuenta("ana", "otro1@correo.com", "8-2-2")))
                .isInstanceOf(ConflictException.class).extracting("code").isEqualTo("USUARIO_YA_REGISTRADO");
        assertThatThrownBy(() -> users.add(cuenta("otro2", "ANA@correo.com", "8-3-3")))
                .isInstanceOf(ConflictException.class).extracting("code").isEqualTo("CORREO_YA_REGISTRADO");
        assertThatThrownBy(() -> users.add(cuenta("otro3", "otro3@correo.com", "8-1-1")))
                .isInstanceOf(ConflictException.class).extracting("code").isEqualTo("DOCUMENTO_YA_REGISTRADO");

        // Los rechazos no dejaron cuentas a medias.
        assertThat(users.existsByUsername("otro1")).isFalse();
        assertThat(users.existsByUsername("otro2")).isFalse();
        assertThat(users.existsByUsername("otro3")).isFalse();
    }

    @Test
    void addConLosMismosDatosEnParaleloDejaPasarSoloUnRegistro() throws Exception {
        // H-04: antes verificar y guardar eran pasos separados y 4 de 10 peticiones "ganaban".
        int hilos = 32;
        AtomicInteger aceptados = new AtomicInteger();
        AtomicInteger rechazados = new AtomicInteger();

        ejecutarEnParalelo(hilos, i -> {
            try {
                users.add(cuenta("race.user", "race@correo.com", "8-700-7000"));
                aceptados.incrementAndGet();
            } catch (ConflictException e) {
                rechazados.incrementAndGet();
            }
        });

        assertThat(aceptados.get()).isEqualTo(1);
        assertThat(rechazados.get()).isEqualTo(hilos - 1);
    }

    @Test
    void addEnParaleloConDatosSolapadosNuncaDuplicaNingunaClave() throws Exception {
        // Cada hilo comparte un dato distinto con otros: usuario, correo o documento.
        int hilos = 30;
        Queue<User> aceptadas = new ConcurrentLinkedQueue<>();

        ejecutarEnParalelo(hilos, i -> {
            String usuario = i % 3 == 0 ? "mismo.usuario" : "u" + i;
            String correo = i % 3 == 1 ? "mismo@correo.com" : "c" + i + "@correo.com";
            String documento = i % 3 == 2 ? "8-9-9" : "8-" + i + "-0";
            User candidata = cuenta(usuario, correo, documento);
            try {
                users.add(candidata);
                aceptadas.add(candidata);
            } catch (ConflictException e) {
                // esperado cuando otro hilo ya tomó alguna de las claves
            }
        });

        // Invariante: entre las cuentas aceptadas no se repite ni usuario, ni correo, ni documento.
        assertThat(aceptadas).isNotEmpty();
        assertThat(aceptadas).extracting(User::username).doesNotHaveDuplicates();
        assertThat(aceptadas).extracting(u -> u.contact().correo()).doesNotHaveDuplicates();
        assertThat(aceptadas).extracting(u -> u.personal().numeroDocumento()).doesNotHaveDuplicates();
    }

    @SuppressWarnings("resource") // el pool se apaga con shutdownNow() en el finally
    private static void ejecutarEnParalelo(int hilos, java.util.function.IntConsumer tarea) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<?>> futuros = new ArrayList<>();
        try {
            for (int i = 0; i < hilos; i++) {
                int n = i;
                futuros.add(pool.submit(() -> {
                    salida.await();
                    tarea.accept(n);
                    return null;
                }));
            }
            salida.countDown();
            for (Future<?> f : futuros) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void buscaUnaCuentaPorCorreoSinDistinguirMayusculas() {
        User guardada = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW);
        users.save(guardada);

        assertThat(users.findByEmail(new Email("ANA.MORALES@correo.com"))).contains(guardada);
        assertThat(users.findByEmail(new Email("otro@correo.com"))).isEmpty();
    }
}
