package com.galileobank.transfers.application;

import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.accounts.application.MoveFundsUseCase.Target;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferErrors;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: ejecuta una transferencia.
 *
 * <p>Orquesta tres módulos sin tocar sus entrañas: {@code accounts} mueve el dinero y protege el saldo,
 * {@code movements} asienta lo que verá cada cliente en su estado de cuenta y este módulo guarda el
 * comprobante. La comisión la fija el servidor según el modo.
 */
public class MakeTransferUseCase {

    private static final String CATEGORY_TRANSFER = "Transferencia";
    private static final String CATEGORY_INCOME = "Ingreso";
    private static final int MAX_REFERENCE_ATTEMPTS = 10;
    private static final int OTHER_BANK_MIN = 3;
    private static final int OTHER_BANK_MAX = 60;

    private final MoveFundsUseCase moveFunds;
    private final RecordMovementUseCase recordMovement;
    private final TransferRepository transfers;
    private final ReferenceGenerator references;
    private final IdGenerator ids;
    private final Clock clock;

    public MakeTransferUseCase(
            MoveFundsUseCase moveFunds, RecordMovementUseCase recordMovement, TransferRepository transfers,
            ReferenceGenerator references, IdGenerator ids, Clock clock) {
        this.moveFunds = moveFunds;
        this.recordMovement = recordMovement;
        this.transfers = transfers;
        this.references = references;
        this.ids = ids;
        this.clock = clock;
    }

    public Transfer execute(MakeTransferCommand command) {
        Target target = targetOf(command);
        Money fee = command.mode().fee();

        MoveFundsUseCase.Result moved = moveFunds.execute(
                command.ownerId(), command.fromAccountId(), target, command.amount(), fee);

        String destination = moved.credited() == null
                ? command.destination().strip()
                : moved.credited().name() + " •••• " + moved.credited().last4();
        Transfer transfer = new Transfer(ids.next(), command.ownerId(), command.mode(), command.fromAccountId(),
                destination, command.amount(), fee, command.concept(), uniqueReference(), clock.instant());

        // Una sola línea para el que paga (monto + comisión), como la muestra el front.
        recordMovement.execute(command.ownerId(), command.fromAccountId(),
                "Transferencia a " + destination, CATEGORY_TRANSFER, transfer.total().negate());
        if (moved.credited() != null) {
            recordMovement.execute(moved.credited().ownerId(), moved.credited().accountId(),
                    "Transferencia recibida", CATEGORY_INCOME, command.amount());
        }
        transfers.save(transfer);
        return transfer;
    }

    /** Interpreta el destino según el modo. Cualquier destino mal formado da el mismo error genérico. */
    private static Target targetOf(MakeTransferCommand command) {
        String destination = command.destination() == null ? "" : command.destination().strip();
        return switch (command.mode()) {
            case PROPIAS -> new Target.OwnAccount(parseId(destination));
            case TERCEROS -> {
                if (!destination.matches("\\d{10}")) {
                    throw TransferErrors.invalidDestination();
                }
                yield new Target.AccountNumber(destination);
            }
            case OTROS -> {
                if (destination.length() < OTHER_BANK_MIN || destination.length() > OTHER_BANK_MAX) {
                    throw TransferErrors.invalidDestination();
                }
                yield new Target.OtherBank();
            }
        };
    }

    private static UUID parseId(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            throw TransferErrors.invalidDestination();
        }
    }

    private String uniqueReference() {
        for (int i = 0; i < MAX_REFERENCE_ATTEMPTS; i++) {
            String candidate = references.next();
            if (!transfers.existsByReference(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No se pudo generar una referencia única");
    }
}
