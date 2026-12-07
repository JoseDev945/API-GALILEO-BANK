package com.galileobank.identity.infrastructure;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.SecurityChange;
import com.galileobank.identity.domain.SecurityProfile;
import com.galileobank.identity.domain.User;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class SecurityInfrastructureTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");

    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final InMemorySecurityProfileRepository profiles = new InMemorySecurityProfileRepository();

    @Test
    void sinPerfilGuardadoSeDevuelveElInicialYUpdateParteDeEl() {
        assertThat(profiles.get(ANA)).isEqualTo(SecurityProfile.initial());

        SecurityProfile changed = profiles.update(ANA, p -> p.withSettings(new SecurityChange(null, true, null)));

        assertThat(changed.settings().dosPasos()).isTrue();
        assertThat(profiles.get(ANA)).isEqualTo(changed);
        assertThat(profiles.get(UUID.randomUUID())).isEqualTo(SecurityProfile.initial()); // las de otro no cambian
    }

    @Test
    void unCambioDeInterruptoresYUnoDeClaveSimultaneosNoSePisan() throws Exception {
        Instant when = Instant.parse("2026-12-06T15:42:10Z");
        for (int vuelta = 0; vuelta < 200; vuelta++) {
            InMemorySecurityProfileRepository repo = new InMemorySecurityProfileRepository();
            CountDownLatch salida = new CountDownLatch(1);

            try (var pool = Executors.newFixedThreadPool(2)) {
                pool.submit(() -> {
                    salida.await();
                    return repo.update(ANA, p -> p.withSettings(new SecurityChange(false, null, null)));
                });
                pool.submit(() -> {
                    salida.await();
                    return repo.update(ANA, p -> p.passwordChangedAt(when));
                });
                salida.countDown();
            }

            assertThat(repo.get(ANA).settings().biometria()).as("vuelta %d", vuelta).isFalse();
            assertThat(repo.get(ANA).passwordChangedAt()).as("vuelta %d", vuelta).isEqualTo(when);
        }
    }

    @Test
    void updateDeUsuarioCambiaYUnoInexistenteEsPerfilNoEncontrado() {
        User ana = User.register(ANA, "ana.morales", "hash", personal(), contact(), NOW).activate();
        users.save(ana);

        User changed = users.update(ANA, u -> u.withPasswordHash("otro"));

        assertThat(changed.passwordHash()).isEqualTo("otro");
        assertThat(users.findById(ANA).orElseThrow().passwordHash()).isEqualTo("otro");
        assertThatThrownBy(() -> users.update(UUID.randomUUID(), u -> u))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.code()).isEqualTo("PERFIL_NO_ENCONTRADO"));
    }

    @Test
    void cambiarElContactoYLaClaveAlMismoTiempoNuncaDevuelveLaClaveVieja() throws Exception {
        for (int vuelta = 0; vuelta < 200; vuelta++) {
            InMemoryUserRepository repo = new InMemoryUserRepository();
            repo.save(User.register(ANA, "ana.morales", "hash-viejo", personal(), contact(), NOW).activate());
            CountDownLatch salida = new CountDownLatch(1);
            ContactData nuevo = new ContactData(new Email("nueva@correo.com"), "+507", "6999-0000", "Panamá", "San Miguelito", "X");

            try (var pool = Executors.newFixedThreadPool(2)) {
                pool.submit(() -> {
                    salida.await();
                    return repo.update(ANA, u -> u.withContact(nuevo));
                });
                pool.submit(() -> {
                    salida.await();
                    return repo.update(ANA, u -> u.withPasswordHash("hash-nuevo"));
                });
                salida.countDown();
            }

            User result = repo.findById(ANA).orElseThrow();
            assertThat(result.passwordHash()).as("vuelta %d", vuelta).isEqualTo("hash-nuevo");
            assertThat(result.contact().celular()).as("vuelta %d", vuelta).isEqualTo("6999-0000");
        }
    }
}
