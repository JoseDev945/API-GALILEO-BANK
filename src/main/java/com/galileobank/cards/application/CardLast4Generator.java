package com.galileobank.cards.application;

/** Puerto de salida: los últimos 4 dígitos de una tarjeta nueva (el resto del número lo asigna el procesador). */
public interface CardLast4Generator {

    String next();
}
