package com.galileobank.identity.application;

/** Puerto de salida: genera códigos numéricos de un solo uso (las pruebas inyectan uno fijo). */
public interface CodeGenerator {

    /** Devuelve un código de 6 dígitos, con ceros a la izquierda si hace falta ("004821"). */
    String next();
}
