package com.galileobank.transfers.application;

import com.galileobank.transfers.domain.Transfer;

/** Puerto de salida: cómo el módulo guarda las transferencias ejecutadas. */
public interface TransferRepository {

    void save(Transfer transfer);

    boolean existsByReference(String reference);
}
