package com.galileobank.identity.domain;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.RateLimitedException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SecurityDomainTest {

    @Test
    void sinTocarNadaLaHuellaYLasAlertasEstanEncendidasYLosDosPasosApagados() {
        SecuritySettings defaults = SecuritySettings.defaults();

        assertThat(defaults.biometria()).isTrue();
        assertThat(defaults.dosPasos()).isFalse();
        assertThat(defaults.alertasAcceso()).isTrue();
    }

    @Test
    void withCambiaSoloLoQueSeEnvia() {
        SecuritySettings changed = SecuritySettings.defaults().with(new SecurityChange(false, null, null));

        assertThat(changed).isEqualTo(new SecuritySettings(false, false, true));
        assertThat(changed.with(new SecurityChange(null, true, false))).isEqualTo(new SecuritySettings(false, true, false));
        assertThat(changed.with(new SecurityChange(null, null, null))).isEqualTo(changed);
    }

    @Test
    void elPerfilInicialNuncaCambioLaClaveYGuardaLaFechaCuandoCambia() {
        SecurityProfile initial = SecurityProfile.initial();
        Instant when = Instant.parse("2026-12-06T15:42:10Z");

        assertThat(initial.passwordChangedAt()).isNull();
        assertThat(initial.settings()).isEqualTo(SecuritySettings.defaults());
        SecurityProfile changed = initial.passwordChangedAt(when).withSettings(new SecurityChange(null, true, null));
        assertThat(changed.passwordChangedAt()).isEqualTo(when); // cambiar un interruptor no borra la fecha
        assertThat(changed.settings().dosPasos()).isTrue();
        assertThat(initial.passwordChangedAt()).isNull(); // el original no cambia
        assertThatThrownBy(() -> initial.passwordChangedAt(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SecurityProfile(null, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void cambiarElHashDeLaClaveNoTocaNadaMas() {
        User ana = User.register(UUID.randomUUID(), "ana.morales", "hash-viejo", personal(), contact(), NOW).activate();

        User changed = ana.withPasswordHash("hash-nuevo");

        assertThat(changed.passwordHash()).isEqualTo("hash-nuevo");
        assertThat(changed).usingRecursiveComparison().ignoringFields("passwordHash").isEqualTo(ana);
        assertThat(ana.passwordHash()).isEqualTo("hash-viejo");
        assertThat(changed.toString()).doesNotContain("hash-nuevo");
    }

    @Test
    void losErroresDeCambioDeClaveTienenSuCodigoEstable() {
        assertThat(IdentityErrors.wrongCurrentPassword()).isInstanceOfSatisfying(BusinessRuleException.class,
                e -> assertThat(e.code()).isEqualTo("CLAVE_ACTUAL_INCORRECTA"));
        assertThat(IdentityErrors.samePassword().code()).isEqualTo("CLAVE_NUEVA_IGUAL");
        RateLimitedException limited = IdentityErrors.tooManyPasswordAttempts(Duration.ofSeconds(42));
        assertThat(limited.code()).isEqualTo("DEMASIADOS_INTENTOS_CLAVE");
        assertThat(limited.getMessage()).contains("42");
        assertThat(IdentityErrors.tooManyPasswordAttempts(Duration.ZERO).getMessage()).contains("1 segundos");
    }
}
