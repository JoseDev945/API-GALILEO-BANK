package com.galileobank.transfers.application;

/** Puerto de salida: genera la referencia que ve el cliente en el comprobante ({@code GB} + 8 dígitos). */
public interface ReferenceGenerator {

    String next();
}
