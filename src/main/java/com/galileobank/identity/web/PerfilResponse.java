package com.galileobank.identity.web;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.User;
import io.swagger.v3.oas.annotations.media.Schema;

/** Datos del cliente para "Mi perfil" y el encabezado de la app. Son datos propios: solo se devuelven al titular. */
@Schema(description = "Perfil del cliente autenticado.")
public record PerfilResponse(
        @Schema(example = "ana.morales") String usuario,
        @Schema(example = "Ana") String nombres,
        @Schema(example = "Morales") String apellidos,
        @Schema(description = "Primera letra del nombre y del apellido", example = "AM") String iniciales,
        @Schema(example = "CEDULA") String tipoDocumento,
        @Schema(example = "8-812-1904") String numeroDocumento,
        @Schema(description = "ISO-8601", example = "1992-03-14") String fechaNacimiento,
        @Schema(example = "FEMENINO") String sexo,
        @Schema(example = "Panameña") String nacionalidad,
        @Schema(example = "SOLTERO") String estadoCivil,
        @Schema(example = "Contadora") String ocupacion,
        @Schema(example = "ana.morales@correo.com") String correo,
        @Schema(description = "Con código de país", example = "+507 6123-4567") String celular,
        @Schema(example = "Panamá") String provincia,
        @Schema(example = "San Miguelito") String distrito,
        @Schema(example = "Calle 50, Edificio Torre Sol") String direccion) {

    static PerfilResponse from(User user) {
        PersonalData p = user.personal();
        ContactData c = user.contact();
        return new PerfilResponse(
                user.username(), p.nombres(), p.apellidos(), p.initials(), p.tipoDocumento().name(),
                p.numeroDocumento(), p.fechaNacimiento().toString(), p.sexo().name(), p.nacionalidad(),
                p.estadoCivil().name(), p.ocupacion(), c.correo().value(), c.codigoPais() + " " + c.celular(),
                c.provincia(), c.distrito(), c.direccion());
    }
}
