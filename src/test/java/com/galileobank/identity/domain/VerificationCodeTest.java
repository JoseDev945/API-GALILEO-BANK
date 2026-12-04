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
    void venceExactamenteEnSuInstanteDeExpiracion() {
        VerificationCode code = VerificationCode.issue(correo, "hash", NOW, Duration.ofMinutes(10));

        assertThat(code.isExpiredAt(NOW.plus(Duration.ofMinutes(10)).minusMillis(1))).isFalse();
        assertThat(code.isExpiredAt(NOW.plus(Duration.ofMinutes(10)))).isTrue();
    }

    @Test
    void sebloqueaAlLlegarAlMaximoDeIntentosFallidos() {
        VerificationCode code = VerificationCode.issue(correo, "hash", NOW, Duration.ofMinutes(10));

        assertThat(code.withFailedAttempt().withFailedAttempt().isLocked(3)).isFalse();
        assertThat(code.withFailedAttempt().withFailedAttempt().withFailedAttempt().isLocked(3)).isTrue();
    }

    @Test
    void unIntentoFallidoNoCambiaElRestoDelCodigo() {
        VerificationCode code = VerificationCode.issue(correo, "hash", NOW, Duration.ofMinutes(10));

        VerificationCode fallido = code.withFailedAttempt();

        assertThat(fallido.attempts()).isEqualTo(1);
        assertThat(code.attempts()).isZero(); // el original es inmutable
        assertThat(fallido.codeHash()).isEqualTo("hash");
        assertThat(fallido.expiresAt()).isEqualTo(code.expiresAt());
        assertThat(fallido.sentAt()).isEqualTo(NOW);
    }

    @Test
    void calculaCuantoFaltaParaPoderReenviar() {
        VerificationCode code = VerificationCode.issue(correo, "hash", NOW, Duration.ofMinutes(10));
        Duration espera = Duration.ofSeconds(60);

        assertThat(code.resendWait(NOW.plusSeconds(20), espera)).isEqualTo(Duration.ofSeconds(40));
        assertThat(code.resendWait(NOW.plusSeconds(60), espera)).isZero();
        assertThat(code.resendWait(NOW.plusSeconds(500), espera)).isZero();
    }

    @Test
    void elToStringNoExponeElHashNiElCorreoCompleto() {
        String texto = VerificationCode.issue(correo, "hash-secreto", NOW, Duration.ofMinutes(10)).toString();

        assertThat(texto).doesNotContain("hash-secreto").doesNotContain("ana.morales@correo.com").contains("ana•••@");
    }
}
