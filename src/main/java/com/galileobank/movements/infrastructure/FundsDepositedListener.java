package com.galileobank.movements.infrastructure;

import com.galileobank.accounts.events.FundsDeposited;
import com.galileobank.movements.application.RecordDepositMovementUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona al evento de cuentas: asienta el depósito. Solo conoce el evento público, no sus clases internas. */
@Component
class FundsDepositedListener {

    private final RecordDepositMovementUseCase recordDeposit;

    FundsDepositedListener(RecordDepositMovementUseCase recordDeposit) {
        this.recordDeposit = recordDeposit;
    }

    @EventListener
    void on(FundsDeposited event) {
        recordDeposit.execute(new RecordDepositMovementUseCase.Command(
                event.ownerId(), event.accountId(), event.concept(), event.amount()));
    }
}
