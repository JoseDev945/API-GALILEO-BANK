package com.galileobank.identity.domain;

import java.time.LocalDate;
import java.util.Locale;

/** Datos personales del cliente (paso 1 del registro en el front). */
public record PersonalData(
        String nombres,
        String apellidos,
        TipoDocumento tipoDocumento,
        String numeroDocumento,
        LocalDate fechaNacimiento,
        Sexo sexo,
        String nacionalidad,
        EstadoCivil estadoCivil,
        String ocupacion) {

    public PersonalData {
        // El número de documento se guarda sin espacios y en mayúsculas para que
        // "pe-1-234" y "PE-1-234" se detecten como el mismo documento al buscar duplicados.
        numeroDocumento = numeroDocumento.trim().toUpperCase(Locale.ROOT);
    }
}
