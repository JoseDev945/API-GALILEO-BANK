package com.galileobank.identity.domain;

/** Datos de contacto y residencia del cliente (paso 2 del registro en el front). */
public record ContactData(
        Email correo,
        String codigoPais,
        String celular,
        String provincia,
        String distrito,
        String direccion) {
}
