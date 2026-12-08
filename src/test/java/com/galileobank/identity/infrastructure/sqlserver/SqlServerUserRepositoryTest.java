package com.galileobank.identity.infrastructure.sqlserver;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.shared.domain.ConflictException;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** La traducción de una violación UNIQUE de la base al error 409 correcto (sin necesitar la base). */
class SqlServerUserRepositoryTest {

    private static RuntimeException traducir(String restriccion) {
        return SqlServerUserRepository.translate(new DataIntegrityViolationException(
                "no se pudo guardar", new SQLException("Violation of UNIQUE KEY constraint '" + restriccion + "'.")));
    }

    private static String codigo(RuntimeException e) {
        assertThat(e).isInstanceOf(ConflictException.class);
        return ((ConflictException) e).code();
    }

    @Test
    void cadaRestriccionUnicaDaSuPropio409() {
        assertThat(codigo(traducir("UQ_UserLogin_Username"))).isEqualTo("USUARIO_YA_REGISTRADO");
        assertThat(codigo(traducir("UX_CustomerContact_Email_Verified"))).isEqualTo("CORREO_YA_REGISTRADO");
        assertThat(codigo(traducir("UX_Customer_Document_Open"))).isEqualTo("DOCUMENTO_YA_REGISTRADO");
    }

    @Test
    void unaViolacionDesconocidaNoSeDisfrazaDeConflicto() {
        DataIntegrityViolationException original = new DataIntegrityViolationException(
                "no se pudo guardar", new SQLException("CHECK constraint 'CK_Customer_Status' conflicted"));

        assertThat(SqlServerUserRepository.translate(original)).isSameAs(original);
    }
}
