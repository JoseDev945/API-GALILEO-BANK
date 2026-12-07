package com.galileobank.transfers.application;

import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.TransferMode;
import java.util.UUID;

/**
 * Orden de transferencia.
 *
 * @param ownerId     cliente autenticado: sale del token, nunca del cuerpo de la petición
 * @param destination según el modo: id de otra cuenta propia, número de cuenta de 10 dígitos de un tercero, o el
 *                    texto del destino en el otro banco
 */
public record MakeTransferCommand(
        UUID ownerId, TransferMode mode, UUID fromAccountId, String destination, Money amount, String concept) {
}
