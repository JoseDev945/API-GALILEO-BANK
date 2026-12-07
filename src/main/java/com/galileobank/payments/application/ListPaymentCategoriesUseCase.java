package com.galileobank.payments.application;

import com.galileobank.payments.domain.PaymentCategory;
import java.util.List;

/** Caso de uso: las categorías de la cuadrícula de la pantalla «Pagos». */
public class ListPaymentCategoriesUseCase {

    private final PaymentCategoryCatalog catalog;

    public ListPaymentCategoriesUseCase(PaymentCategoryCatalog catalog) {
        this.catalog = catalog;
    }

    public List<PaymentCategory> execute() {
        return catalog.all();
    }
}
