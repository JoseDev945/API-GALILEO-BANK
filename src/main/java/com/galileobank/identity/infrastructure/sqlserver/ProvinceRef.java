package com.galileobank.identity.infrastructure.sqlserver;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Fila del catálogo {@code ref.Province}. Solo lectura: el catálogo lo mantiene el dueño de la base. */
@Entity
@Table(schema = "ref", name = "Province")
class ProvinceRef {

    @Id
    @Column(name = "ProvinceId")
    short id;

    @Column(name = "Name", nullable = false)
    String name;
}
