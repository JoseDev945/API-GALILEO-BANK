package com.galileobank.payments.application;

import com.galileobank.payments.domain.PaymentReceipt;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta los comprobantes de los pagos ya cobrados. */
public interface PaymentReceiptRepository {

    void save(PaymentReceipt receipt);

    /** Los últimos {@code limit} pagos cobrados del cliente, el más reciente primero. */
    List<PaymentReceipt> findLatestByOwner(UUID ownerId, int limit);
}
