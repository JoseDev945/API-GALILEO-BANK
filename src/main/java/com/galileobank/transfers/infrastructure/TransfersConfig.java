package com.galileobank.transfers.infrastructure;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.transfers.application.MakeTransferUseCase;
import com.galileobank.transfers.application.ReferenceGenerator;
import com.galileobank.transfers.application.TransferRepository;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de transferencias: casos de uso (clases Java puras) y adaptadores. */
@Configuration
@EnableConfigurationProperties(TransferLimitsProperties.class)
class TransfersConfig {

    @Bean
    ReferenceGenerator referenceGenerator() {
        return new SecureRandomReferenceGenerator();
    }

    @Bean
    MakeTransferUseCase makeTransferUseCase(
            AccountsApi accounts, EventPublisher events, TransferRepository transfers,
            ReferenceGenerator references, IdGenerator ids, Clock clock, TransferLimitsProperties limits) {
        return new MakeTransferUseCase(accounts, events, transfers, references, ids, clock, limits.toLimits());
    }
}
