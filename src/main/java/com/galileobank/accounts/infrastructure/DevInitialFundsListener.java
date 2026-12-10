package com.galileobank.accounts.infrastructure;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.Money;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Solo desarrollo: al activarse un cliente deposita un saldo de prueba en su cuenta de ahorros, para poder
 * probar transferencias y pagos de punta a punta (toda cuenta nace en 0). Corre después de
 * {@link UserActivatedListener}, que es quien abre la cuenta.
 */
@Component
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
@EnableConfigurationProperties(DevFundsProperties.class)
class DevInitialFundsListener {

    static final int ORDER = UserActivatedListener.ORDER + 1;

    private final DevFundsProperties properties;
    private final AccountRepository accounts;
    private final AccountsApi accountsApi;

    DevInitialFundsListener(DevFundsProperties properties, AccountRepository accounts, AccountsApi accountsApi) {
        this.properties = properties;
        this.accounts = accounts;
        this.accountsApi = accountsApi;
    }

    @EventListener
    @Order(ORDER)
    void on(UserActivated event) {
        if (!properties.configured()) {
            return;
        }
        accounts.findByOwner(event.userId()).stream()
                .filter(a -> a.type() == AccountType.AHORROS)
                .findFirst()
                .ifPresent(savings -> accountsApi.deposit(
                        savings.id(), Money.of(properties.initialBalance()), "Saldo inicial de prueba"));
    }
}
