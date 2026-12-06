package com.galileobank.identity.domain;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.BusinessRuleException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserTest {

    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");

    private User registrar(LocalDate nacimiento, Instant ahora) {
        return User.register(ID, "ana.morales", "hash-bcrypt", personal(nacimiento), contact(), ahora);
    }

    @Test
    void unaCuentaNuevaQuedaPendienteDeVerificacion() {
        User user = registrar(LocalDate.of(1992, 3, 14), NOW);

        assertThat(user.status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(user.createdAt()).isEqualTo(NOW);
        assertThat(user.id()).isEqualTo(ID);
    }

    @Test
    void aceptaAQuienCumpleDieciochoHoy() {
        // Hoy en Panamá es 2026-12-04; nació el 2008-12-04: cumple 18 exactamente hoy.
        assertThat(registrar(LocalDate.of(2008, 12, 4), NOW).status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
    }

    @Test
    void rechazaAQuienCumpleDieciochoManana() {
        assertThatThrownBy(() -> registrar(LocalDate.of(2008, 12, 5), NOW))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("MENOR_DE_EDAD");
    }

    @Test
    void laEdadSeCalculaConElCalendarioDePanamaNoElDeUtc() {
        // 02:00 UTC del 5 de diciembre = 21:00 del 4 de diciembre en Panamá (UTC-5).
        // Quien nació el 2008-12-05 todavía no cumple 18 en Panamá, aunque en UTC ya sería el día.
        Instant madrugadaUtc = Instant.parse("2026-12-05T02:00:00Z");

        assertThatThrownBy(() -> registrar(LocalDate.of(2008, 12, 5), madrugadaUtc))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void activarCambiaSoloElEstado() {
        User pendiente = registrar(LocalDate.of(1992, 3, 14), NOW);

        User activa = pendiente.activate();

        assertThat(activa.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(activa).usingRecursiveComparison().ignoringFields("status").isEqualTo(pendiente);
        assertThat(pendiente.status()).isEqualTo(UserStatus.PENDING_VERIFICATION); // el original no cambia
    }

    @Test
    void elToStringNoExponeElHashNiDatosPersonales() {
        String texto = registrar(LocalDate.of(1992, 3, 14), NOW).toString();

        assertThat(texto).contains("ana.morales").doesNotContain("hash-bcrypt").doesNotContain("8-812-1904");
    }

    @Test
    void elNumeroDeDocumentoSeNormalizaAMayusculasSinEspacios() {
        PersonalData datos = new PersonalData("Ana", "Morales", TipoDocumento.PASAPORTE, "  pe-1-234 ",
                LocalDate.of(1992, 3, 14), Sexo.FEMENINO, "Panameña", EstadoCivil.OTRO, "Contadora");

        assertThat(datos.numeroDocumento()).isEqualTo("PE-1-234");
    }
}
