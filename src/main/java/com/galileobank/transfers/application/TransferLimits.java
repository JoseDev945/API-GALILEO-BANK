package com.galileobank.transfers.application;

import com.galileobank.shared.domain.Money;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Límites de lo que un cliente puede enviar <b>fuera de sus propias cuentas</b> (a terceros y a otros bancos).
 * Frenan el daño de una cuenta comprometida o de un error: aunque alguien tenga el token, no puede vaciar la cuenta
 * de golpe. Entre cuentas propias no hay límite porque el dinero no sale del cliente.
 *
 * @param perTransfer máximo de una sola transferencia (solo el monto, sin comisión)
 * @param perDay      máximo acumulado en el día del cliente
 * @param zone        zona que define cuándo empieza y termina «el día» (la del banco, no la del servidor)
 */
public record TransferLimits(Money perTransfer, Money perDay, ZoneId zone) {

    public TransferLimits {
        Objects.requireNonNull(zone, "La zona horaria no puede ser nula");
        if (perTransfer == null || !perTransfer.isPositive() || perDay == null || !perDay.isPositive()) {
            throw new IllegalArgumentException("Los límites deben ser mayores que cero");
        }
        if (perTransfer.compareTo(perDay) > 0) {
            throw new IllegalArgumentException("El límite por transferencia no puede superar el diario");
        }
    }
}
