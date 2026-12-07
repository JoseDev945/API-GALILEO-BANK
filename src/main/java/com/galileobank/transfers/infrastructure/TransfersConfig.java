package com.galileobank.transfers.infrastructure;

import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.transfers.application.MakeTransferUseCase;
import com.galileobank.transfers.application.ReferenceGenerator;
import com.galileobank.transfers.application.TransferRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de transferencias: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class TransfersConfig {

    @Bean
    ReferenceGenerator referenceGenerator() {
        return new SecureRandomReferenceGenerator();
    }

    @Bean
    MakeTransferUseCase makeTransferUseCase(
            MoveFundsUseCase moveFunds, RecordMovementUseCase recordMovement, TransferRepository transfers,
            ReferenceGenerator references, IdGenerator ids, Clock clock) {
        return new MakeTransferUseCase(moveFunds, recordMovement, transfers, references, ids, clock);
    }
}
