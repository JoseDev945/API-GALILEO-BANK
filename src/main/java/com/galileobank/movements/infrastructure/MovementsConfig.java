package com.galileobank.movements.infrastructure;

import com.galileobank.movements.application.ListMovementsUseCase;
import com.galileobank.movements.application.MovementRepository;
import com.galileobank.movements.application.RecordDepositMovementUseCase;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.movements.application.RecordPaymentMovementUseCase;
import com.galileobank.movements.application.RecordTransferMovementsUseCase;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de movimientos: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class MovementsConfig {

    @Bean
    RecordMovementUseCase recordMovementUseCase(
            MovementRepository movements, IdGenerator ids, EventPublisher events, Clock clock) {
        return new RecordMovementUseCase(movements, ids, events, clock);
    }

    @Bean
    RecordTransferMovementsUseCase recordTransferMovementsUseCase(RecordMovementUseCase recordMovement) {
        return new RecordTransferMovementsUseCase(recordMovement);
    }

    @Bean
    RecordDepositMovementUseCase recordDepositMovementUseCase(RecordMovementUseCase recordMovement) {
        return new RecordDepositMovementUseCase(recordMovement);
    }

    @Bean
    RecordPaymentMovementUseCase recordPaymentMovementUseCase(RecordMovementUseCase recordMovement) {
        return new RecordPaymentMovementUseCase(recordMovement);
    }

    @Bean
    ListMovementsUseCase listMovementsUseCase(MovementRepository movements) {
        return new ListMovementsUseCase(movements);
    }
}
