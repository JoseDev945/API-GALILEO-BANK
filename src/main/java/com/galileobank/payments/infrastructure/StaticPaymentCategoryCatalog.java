package com.galileobank.payments.infrastructure;

import com.galileobank.payments.application.PaymentCategoryCatalog;
import com.galileobank.payments.domain.PaymentCategory;
import java.util.List;
import java.util.Optional;

/**
 * Categorías fijas en el código: son contenido del banco, no datos de clientes. Cuando haya convenios reales con
 * proveedores este adaptador se cambia por uno que lea de la base de datos; el resto no se entera.
 */
class StaticPaymentCategoryCatalog implements PaymentCategoryCatalog {

    private static final List<PaymentCategory> CATEGORIES = List.of(
            new PaymentCategory("electricidad", "Electricidad", "bolt"),
            new PaymentCategory("agua", "Agua", "drop"),
            new PaymentCategory("internet-tv", "Internet y TV", "wifi"),
            new PaymentCategory("telefonia", "Telefonía", "phone"),
            new PaymentCategory("tarjetas", "Tarjetas", "card"),
            new PaymentCategory("prestamos", "Préstamos", "bank"));

    @Override
    public List<PaymentCategory> all() {
        return CATEGORIES;
    }

    @Override
    public Optional<PaymentCategory> findById(String id) {
        return CATEGORIES.stream().filter(c -> c.id().equals(id)).findFirst();
    }
}
