package com.galileobank.fixtureb.application;

import com.galileobank.fixtureb.domain.Entidad;

/** Caso de uso privado de un módulo ficticio; usa su propio dominio, lo cual es válido. */
public class Interno {

    private final Entidad entidad = new Entidad();

    public Entidad entidad() {
        return entidad;
    }
}
