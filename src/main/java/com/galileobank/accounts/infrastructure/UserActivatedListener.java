package com.galileobank.accounts.infrastructure;

import com.galileobank.accounts.application.OpenSavingsAccountUseCase;
import com.galileobank.identity.events.UserActivated;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Reacciona al evento de identidad: al activarse un cliente se le abre su cuenta de ahorros.
 * Solo conoce el evento público de identidad, no sus clases internas.
 */
@Component
class UserActivatedListener {

    /** Va primero: otros oyentes del mismo evento (p. ej. el saldo de prueba) necesitan que la cuenta ya exista. */
    static final int ORDER = 0;

    private final OpenSavingsAccountUseCase openSavings;

    UserActivatedListener(OpenSavingsAccountUseCase openSavings) {
        this.openSavings = openSavings;
    }

    @EventListener
    @Order(ORDER)
    void on(UserActivated event) {
        openSavings.execute(event.userId());
    }
}
