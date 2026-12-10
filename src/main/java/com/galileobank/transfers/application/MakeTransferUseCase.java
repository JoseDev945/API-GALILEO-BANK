package com.galileobank.transfers.application;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.accounts.api.AccountsApi.Target;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferErrors;
import com.galileobank.transfers.domain.TransferMode;
import com.galileobank.transfers.events.TransferCompleted;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Caso de uso: ejecuta una transferencia.
 *
 * <p>Orquesta sin tocar las entrañas de otros módulos: {@code accounts} mueve el dinero y protege el saldo
 * (respuesta inmediata, por su API) y este módulo guarda el comprobante. Después publica {@link TransferCompleted}
 * y {@code movements} asienta lo que verá cada cliente en su estado de cuenta. La comisión la fija el servidor
 * según el modo.
 */
public class MakeTransferUseCase {

    private static final int MAX_REFERENCE_ATTEMPTS = 10;
    private static final int OTHER_BANK_MIN = 3;
    private static final int OTHER_BANK_MAX = 60;

    private final AccountsApi accounts;
    private final EventPublisher events;
    private final TransferRepository transfers;
    private final ReferenceGenerator references;
    private final IdGenerator ids;
    private final Clock clock;
    private final TransferLimits limits;
    /** Un cerrojo por cliente (a franjas): la revisión del límite y el guardado de la transferencia no se intercalan. */
    private final Object[] ownerLocks = new Object[64];

    public MakeTransferUseCase(
            AccountsApi accounts, EventPublisher events, TransferRepository transfers,
            ReferenceGenerator references, IdGenerator ids, Clock clock, TransferLimits limits) {
        this.accounts = accounts;
        this.events = events;
        this.transfers = transfers;
        this.references = references;
        this.ids = ids;
        this.clock = clock;
        this.limits = limits;
        for (int i = 0; i < ownerLocks.length; i++) {
            ownerLocks[i] = new Object();
        }
    }

    public Transfer execute(MakeTransferCommand command) {
        Target target = targetOf(command);
        Money fee = command.mode().fee();

        AccountsApi.Result moved;
        Transfer transfer;
        // Revisar el límite diario y guardar la transferencia es un solo paso por cliente: dos envíos simultáneos
        // no pueden pasar los dos con el mismo cupo. (Con varias instancias o SQL Server esto debe ser una
        // transacción serializable o una reserva de cupo en la base; el cerrojo solo cubre un proceso.)
        synchronized (ownerLocks[Math.floorMod(command.ownerId().hashCode(), ownerLocks.length)]) {
            enforceLimits(command);
            moved = accounts.moveFunds(
                    command.ownerId(), command.fromAccountId(), target, command.amount(), fee);
            String destination = moved.credited() == null
                    ? command.destination().strip()
                    : moved.credited().name() + " •••• " + moved.credited().last4();
            transfer = new Transfer(ids.next(), command.ownerId(), command.mode(), command.fromAccountId(),
                    destination, command.amount(), fee, command.concept(), uniqueReference(), clock.instant());
            transfers.save(transfer);
        }
        // Se avisa solo cuando el comprobante ya quedó guardado; los asientos los decide quien escucha.
        events.publish(new TransferCompleted(transfer.id(), command.ownerId(), command.fromAccountId(),
                transfer.destination(), command.amount(), fee,
                moved.credited() == null ? null : moved.credited().ownerId(),
                moved.credited() == null ? null : moved.credited().accountId(), transfer.occurredAt()));
        return transfer;
    }

    /**
     * Aplica los límites a lo que sale de las cuentas del cliente. Entre cuentas propias no hay límite: el dinero no
     * sale de él. Se revisa antes de mover nada, así que un rechazo no toca saldos.
     */
    private void enforceLimits(MakeTransferCommand command) {
        if (command.mode() == TransferMode.PROPIAS) {
            return;
        }
        if (command.amount().compareTo(limits.perTransfer()) > 0) {
            throw TransferErrors.perTransferLimit(limits.perTransfer());
        }
        // «El día» es el del banco (su zona), no el del servidor ni el del cliente.
        LocalDate today = LocalDate.now(clock.withZone(limits.zone()));
        Instant from = today.atStartOfDay(limits.zone()).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(limits.zone()).toInstant();
        Money remaining = limits.perDay().minus(transfers.sentOutsideOwnAccounts(command.ownerId(), from, to));
        if (command.amount().compareTo(remaining) > 0) {
            throw TransferErrors.dailyLimit(remaining.isNegative() ? Money.ZERO : remaining);
        }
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
