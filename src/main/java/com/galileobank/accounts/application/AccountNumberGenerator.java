package com.galileobank.accounts.application;

/** Puerto de salida: genera números de cuenta de 10 dígitos (impredecibles, no consecutivos). */
public interface AccountNumberGenerator {

    String next();
}
