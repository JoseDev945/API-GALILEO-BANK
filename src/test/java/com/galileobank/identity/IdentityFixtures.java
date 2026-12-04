package com.galileobank.identity;

import com.galileobank.identity.application.RegisterUserCommand;
import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.EstadoCivil;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.Sexo;
import com.galileobank.identity.domain.TipoDocumento;
import java.time.Instant;
import java.time.LocalDate;

/** Datos de ejemplo (los de Ana Morales del prototipo) para no repetirlos en cada prueba. */
public final class IdentityFixtures {

    /** 2026-12-04 15:00 en Panamá. */
    public static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

    private IdentityFixtures() {
    }

    public static PersonalData personal() {
        return personal(LocalDate.of(1992, 3, 14));
    }

    public static PersonalData personal(LocalDate nacimiento) {
        return new PersonalData("Ana", "Morales", TipoDocumento.CEDULA, "8-812-1904", nacimiento,
                Sexo.FEMENINO, "Panameña", EstadoCivil.SOLTERO, "Contadora");
    }

    public static ContactData contact() {
        return new ContactData(new Email("ana.morales@correo.com"), "+507", "6123-4567",
                "Panamá", "San Miguelito", "Calle 50, Edificio Torre Sol");
    }

    public static RegisterUserCommand command() {
        return new RegisterUserCommand("ana.morales", "Contraseña-123", personal(), contact());
    }
}
