package com.galileobank.identity.infrastructure.sqlserver;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.EstadoCivil;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.Sexo;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import com.galileobank.shared.domain.DomainException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CustomerMapperTest {

    private static final Clock RELOJ = Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("00000000-0000-7000-8000-000000000001");

    private final CustomerMapper mapper = new CustomerMapper(
            new Provinces(List.of(ProvincesTest.fila(8, "Panamá"), ProvincesTest.fila(3, "Colón"))), RELOJ);

    private static User cuenta() {
        // El fixture usa distrito "San Miguelito" en provincia "Panamá".
        return User.register(ID, "ana.morales", "hash-" + "x".repeat(40), personal(), contact(), NOW);
    }

    private static void esperaError(Runnable accion, String codigo) {
        Throwable error = catchThrowable(accion::run);
        assertThat(error).isInstanceOf(DomainException.class);
        assertThat(((DomainException) error).code()).isEqualTo(codigo);
    }

    @Test
    void unaCuentaNuevaSeGuardaYSeLeeIgual() {
        User original = cuenta();

        User leida = mapper.toUser(mapper.toNewRecord(original));

        assertThat(leida).isEqualTo(original);
    }

    @Test
    void laCuentaNuevaQuedaPendienteConElCorreoSinVerificar() {
        CustomerRecord fila = mapper.toNewRecord(cuenta());

        assertThat(fila.status).isEqualTo("PENDING");
        assertThat(fila.emailVerifiedAtUtc).isNull();
        assertThat(fila.publicId).isEqualTo(ID);
        assertThat(fila.createdAtUtc).isEqualTo(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
        assertThat(fila.passwordChangedAtUtc).isEqualTo(fila.createdAtUtc);
    }

    @Test
    void usaLosIdsDeLosCatalogosDeLaBase() {
        CustomerRecord fila = mapper.toNewRecord(cuenta());

        assertThat(fila.documentTypeId).isEqualTo((short) 1); // CEDULA
        assertThat(fila.sexId).isEqualTo((short) 1); // F
        assertThat(fila.maritalStatusId).isEqualTo((short) 1); // SOLTERO
        assertThat(fila.nationalityCountryId).isEqualTo((short) 1); // PA
        assertThat(fila.provinceId).isEqualTo((short) 8);
    }

    @Test
    void mapeaCadaValorDeLosEnumsEnAmbosSentidos() {
        PersonalData pasaporte = new PersonalData("Luis", "Gómez", TipoDocumento.PASAPORTE, "PA123456",
                LocalDate.of(1985, 5, 5), Sexo.MASCULINO, "Panameño", EstadoCivil.CASADO, "Ingeniero");
        User casado = User.register(ID, "luis.gomez", "h".repeat(60), pasaporte, contact(), NOW);
        assertThat(mapper.toUser(mapper.toNewRecord(casado)).personal())
                .isEqualTo(new PersonalData("Luis", "Gómez", TipoDocumento.PASAPORTE, "PA123456",
                        LocalDate.of(1985, 5, 5), Sexo.MASCULINO, "Panameña", EstadoCivil.CASADO, "Ingeniero"));

        PersonalData otro = new PersonalData("Eva", "Ruiz", TipoDocumento.CEDULA, "8-1-1",
                LocalDate.of(1985, 5, 5), Sexo.FEMENINO, "Panameña", EstadoCivil.OTRO, "Médica");
        CustomerRecord fila = mapper.toNewRecord(User.register(ID, "eva.ruiz1", "h".repeat(60), otro, contact(), NOW));
        assertThat(fila.maritalStatusId).isEqualTo((short) 3);
        assertThat(mapper.toUser(fila).personal().estadoCivil()).isEqualTo(EstadoCivil.OTRO);
    }

    @Test
    void elCelularSeGuardaSoloConDigitosYSeMuestraConGuion() {
        CustomerRecord fila = mapper.toNewRecord(cuenta()); // "6123-4567"

        assertThat(fila.phoneNumber).isEqualTo("61234567");
        assertThat(mapper.toUser(fila).contact().celular()).isEqualTo("6123-4567");
    }

    @Test
    void unCelularDeOtroLargoSeMuestraTalCual() {
        ContactData largo = new ContactData(new Email("a@b.com"), "+1", "212 555 0100", "Panamá", "X", "Y");
        CustomerRecord fila = mapper.toNewRecord(
                User.register(ID, "ana.morales", "h".repeat(60), personal(), largo, NOW));

        assertThat(fila.phoneNumber).isEqualTo("2125550100");
        assertThat(mapper.toUser(fila).contact().celular()).isEqualTo("2125550100");
    }

    @Test
    void uncelularConMenosDeSeisDigitosSeRechaza() {
        ContactData corto = new ContactData(new Email("a@b.com"), "+507", "1-2-3", "Panamá", "X", "Y");
        User user = User.register(ID, "ana.morales", "h".repeat(60), personal(), corto, NOW);

        esperaError(() -> mapper.toNewRecord(user), "CELULAR_INVALIDO");
    }

    @Test
    void soloSeAceptaLaNacionalidadPanamena() {
        PersonalData colombiana = new PersonalData("Eva", "Ruiz", TipoDocumento.CEDULA, "8-1-1",
                LocalDate.of(1985, 5, 5), Sexo.FEMENINO, "Colombiana", EstadoCivil.SOLTERO, "Médica");
        User user = User.register(ID, "eva.ruiz1", "h".repeat(60), colombiana, contact(), NOW);

        esperaError(() -> mapper.toNewRecord(user), "NACIONALIDAD_NO_SOPORTADA");
    }

    @Test
    void laNacionalidadPanamenaSeAceptaSinTildesYEnMasculino() {
        for (String n : List.of("panamena", "PANAMEÑO", "Panamá")) {
            PersonalData p = new PersonalData("Eva", "Ruiz", TipoDocumento.CEDULA, "8-1-1",
                    LocalDate.of(1985, 5, 5), Sexo.FEMENINO, n, EstadoCivil.SOLTERO, "Médica");
            User user = User.register(ID, "eva.ruiz1", "h".repeat(60), p, contact(), NOW);

            assertThat(mapper.toNewRecord(user).nationalityCountryId).isEqualTo((short) 1);
        }
    }

    @Test
    void unaProvinciaDesconocidaSeRechaza() {
        ContactData otra = new ContactData(new Email("a@b.com"), "+507", "6123-4567", "Narnia", "X", "Y");
        User user = User.register(ID, "ana.morales", "h".repeat(60), personal(), otra, NOW);

        esperaError(() -> mapper.toNewRecord(user), "PROVINCIA_INVALIDA");
    }

    @Test
    void alActivarseSeAnotaCuandoSeVerificoElCorreoUnaSolaVez() {
        CustomerRecord fila = mapper.toNewRecord(cuenta());

        mapper.copyInto(fila, cuenta().activate());

        assertThat(fila.status).isEqualTo("ACTIVE");
        LocalDateTime verificado = LocalDateTime.ofInstant(RELOJ.instant(), ZoneOffset.UTC);
        assertThat(fila.emailVerifiedAtUtc).isEqualTo(verificado);

        // Un guardado posterior no mueve la fecha de verificación.
        CustomerMapper masTarde = new CustomerMapper(
                new Provinces(List.of(ProvincesTest.fila(8, "Panamá"))), Clock.fixed(NOW.plusSeconds(9999), ZoneOffset.UTC));
        masTarde.copyInto(fila, cuenta().activate());
        assertThat(fila.emailVerifiedAtUtc).isEqualTo(verificado);
        assertThat(mapper.toUser(fila).status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void cambiarLaClaveActualizaLaFechaDelUltimoCambioPeroGuardarSinCambiarlaNo() {
        CustomerRecord fila = mapper.toNewRecord(cuenta());
        LocalDateTime alta = fila.passwordChangedAtUtc;

        mapper.copyInto(fila, cuenta()); // mismo hash
        assertThat(fila.passwordChangedAtUtc).isEqualTo(alta);

        String nuevo = "otro-" + "y".repeat(40);
        mapper.copyInto(fila, cuenta().withPasswordHash(nuevo));
        assertThat(fila.passwordHash).isEqualTo(nuevo);
        assertThat(fila.passwordChangedAtUtc).isEqualTo(LocalDateTime.ofInstant(RELOJ.instant(), ZoneOffset.UTC));
    }

    @Test
    void unEstadoQueLaApiNoConoceNuncaSeConvierteEnUnaCuenta() {
        CustomerRecord fila = mapper.toNewRecord(cuenta());
        fila.status = "SUSPENDED";

        Throwable error = catchThrowable(() -> mapper.toUser(fila));

        assertThat(error).isInstanceOf(IllegalStateException.class).hasMessageContaining("SUSPENDED");
    }

    @Test
    void lasFechasSeCortanAMilisegundosComoLaColumnaDatetime2Tres() {
        User conNanos = new User(ID, "ana.morales", "h".repeat(60), personal(), contact(), UserStatus.PENDING_VERIFICATION,
                NOW.plusNanos(123_456_789));

        User leida = mapper.toUser(mapper.toNewRecord(conNanos));

        assertThat(leida.createdAt()).isEqualTo(NOW.plusNanos(123_000_000));
    }
}
