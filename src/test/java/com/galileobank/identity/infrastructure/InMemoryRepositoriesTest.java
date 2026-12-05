package com.galileobank.identity.infrastructure;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.VerificationCode;
import java.time.Duration;
import java.util.UUID;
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

    @Test
    void buscaUnaCuentaPorCorreoSinDistinguirMayusculas() {
        User guardada = User.register(UUID.randomUUID(), "ana.morales", "hash", personal(), contact(), NOW);
        users.save(guardada);

        assertThat(users.findByEmail(new Email("ANA.MORALES@correo.com"))).contains(guardada);
        assertThat(users.findByEmail(new Email("otro@correo.com"))).isEmpty();
    }
}
