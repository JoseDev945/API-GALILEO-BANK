package com.galileobank.accounts.infrastructure;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.accounts.application.AccountNumberGenerator;
import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.application.AccountsService;
import com.galileobank.accounts.application.DepositFundsUseCase;
import com.galileobank.accounts.application.ListAccountsUseCase;
import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.accounts.application.OpenSavingsAccountUseCase;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de cuentas: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class AccountsConfig {

    @Bean
    AccountNumberGenerator accountNumberGenerator() {
        return new SecureRandomAccountNumberGenerator();
    }

    @Bean
    OpenSavingsAccountUseCase openSavingsAccountUseCase(
            AccountRepository accounts, AccountNumberGenerator numbers, IdGenerator ids, Clock clock) {
        return new OpenSavingsAccountUseCase(accounts, numbers, ids, clock);
    }

    @Bean
    ListAccountsUseCase listAccountsUseCase(AccountRepository accounts) {
        return new ListAccountsUseCase(accounts);
    }

    @Bean
    AccountsApi accountsApi(AccountRepository accounts, EventPublisher events, Clock clock) {
        return new AccountsService(new MoveFundsUseCase(accounts), new DepositFundsUseCase(accounts, events, clock));
    }
}
