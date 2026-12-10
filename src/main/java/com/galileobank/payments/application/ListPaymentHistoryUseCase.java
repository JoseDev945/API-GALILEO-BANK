package com.galileobank.payments.application;

import com.galileobank.payments.domain.PaymentReceipt;
import java.util.List;
import java.util.UUID;

/**
 * Caso de uso: el historial de pagos de servicios ya cobrados del cliente, el más reciente primero. Complementa
 * «Próximos pagos» (lo que falta por pagar); el rastro en el estado de cuenta sigue siendo el movimiento.
 */
public class ListPaymentHistoryUseCase {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 100;

    private final PaymentReceiptRepository receipts;

    public ListPaymentHistoryUseCase(PaymentReceiptRepository receipts) {
        this.receipts = receipts;
    }

    /** @param limit cuántos devolver; si es menor que 1 se usan {@value #DEFAULT_LIMIT} y nunca más de {@value #MAX_LIMIT} */
    public List<PaymentReceipt> execute(UUID ownerId, int limit) {
        int effective = limit < 1 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        return receipts.findLatestByOwner(ownerId, effective);
    }
}
