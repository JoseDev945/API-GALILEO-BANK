package com.galileobank.shared.domain;

import java.util.UUID;

/**
 * Puerto para generar identificadores de entidades.
 *
 * <p>Es una interfaz para que el dominio no dependa de cómo se crean los ids y para que
 * las pruebas puedan inyectar ids predecibles. El front los trata como texto opaco
 * ({@code id: string}), así que el formato interno puede cambiar sin afectarlo.
 */
public interface IdGenerator {

    UUID next();
}
