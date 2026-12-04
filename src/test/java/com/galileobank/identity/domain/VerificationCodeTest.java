package com.galileobank.identity.domain;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class VerificationCodeTest {

    private final Email correo = new Email("ana.morales@correo.com");

    @Test
    void unCodigoNuevoVenceDespuesDeSuVigenciaYNoTieneIntentosFallidos() {
        VerificationCode code = VerificationCode.issue(correo, "hash", NOW, Duration.ofMinutes(10));

        assertThat(code.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
        assertThat(code.sentAt()).isEqualTo(NOW);
        assertThat(code.attempts()).isZero();
        assertThat(code.codeHash()).isEqualTo("hash");
    }

    @Test
    void elToStringNoExponeElHashNiElCorreoCompleto() {
        String texto = VerificationCode.issue(correo, "hash-secreto", NOW, Duration.ofMinutes(10)).toString();

        assertThat(texto).doesNotContain("hash-secreto").doesNotContain("ana.morales@correo.com").contains("ana•••@");
    }
}
