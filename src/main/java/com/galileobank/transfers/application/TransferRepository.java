package com.galileobank.transfers.application;

import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.Transfer;
import java.time.Instant;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda las transferencias ejecutadas. */
public interface TransferRepository {

    void save(Transfer transfer);

    boolean existsByReference(String reference);

    /**
     * Suma de los montos (sin comisión) que el cliente envió <b>fuera de sus cuentas</b> (terceros y otros bancos,
     * no entre cuentas propias) en {@code [from, to)}. Es lo que se compara con el límite diario.
     */
    Money sentOutsideOwnAccounts(UUID ownerId, Instant from, Instant to);
}
