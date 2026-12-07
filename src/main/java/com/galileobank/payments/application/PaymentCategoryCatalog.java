package com.galileobank.payments.application;

import com.galileobank.payments.domain.PaymentCategory;
import java.util.List;
import java.util.Optional;

/** Puerto de salida: de dónde salen las categorías de servicios que se pueden pagar. */
public interface PaymentCategoryCatalog {

    /** Todas las categorías, en el orden en que se muestran. */
    List<PaymentCategory> all();

    Optional<PaymentCategory> findById(String id);
}
