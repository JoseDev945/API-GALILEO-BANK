package com.galileobank.cards.domain;

import com.galileobank.shared.domain.Money;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Tarjeta de un cliente.
 *
 * <p><b>Solo guarda los últimos 4 dígitos.</b> El número completo (PAN) lo maneja el procesador de tarjetas y
 * no debe existir en nuestra base de datos ni en nuestros logs: aquí nunca hace falta.
 *
 * @param holderName     nombre impreso en la tarjeta, en mayúsculas
 * @param expires        mes y año de vencimiento
 * @param creditLimit    solo en crédito: línea total; nulo en débito
 * @param available      solo en crédito: crédito disponible; nulo en débito
 * @param blocked        bloqueada por el cliente: no autoriza ninguna compra
 * @param onlinePurchases autoriza compras por internet
 * @param international  autoriza compras en el extranjero
 */
public record Card(
        UUID id, UUID ownerId, CardType type, CardNetwork network, String last4, String holderName,
        YearMonth expires, Money creditLimit, Money available, boolean blocked, boolean onlinePurchases,
        boolean international) {

    public Card {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(ownerId, "El cliente no puede ser nulo");
        Objects.requireNonNull(type, "El tipo no puede ser nulo");
        Objects.requireNonNull(network, "La red no puede ser nula");
        Objects.requireNonNull(expires, "El vencimiento no puede ser nulo");
        if (last4 == null || !last4.matches("\\d{4}")) {
            throw new IllegalArgumentException("Los últimos 4 dígitos deben ser 4 números");
        }
        if (holderName == null || holderName.isBlank()) {
            throw new IllegalArgumentException("El titular no puede estar vacío");
        }
        boolean hasAnyCredit = creditLimit != null || available != null;
        boolean hasAllCredit = creditLimit != null && available != null;
        if (type == CardType.CREDITO ? !hasAllCredit : hasAnyCredit) {
            throw new IllegalArgumentException("Solo una tarjeta de crédito lleva límite y disponible, y ambos");
        }
        holderName = holderName.strip();
    }

    /** Emite una tarjeta de débito nueva: activa, con compras en línea y sin uso internacional (lo más prudente). */
    public static Card issueDebit(
            UUID id, UUID ownerId, CardNetwork network, String last4, String holderName, YearMonth expires) {
        return new Card(id, ownerId, CardType.DEBITO, network, last4, holderName, expires, null, null,
                false, true, false);
    }

    /** Cambia solo los interruptores que se envíen ({@code null} = dejar como estaba). */
    public Card withSettings(Boolean blocked, Boolean onlinePurchases, Boolean international) {
        return new Card(id, ownerId, type, network, last4, holderName, expires, creditLimit, available,
                blocked == null ? this.blocked : blocked,
                onlinePurchases == null ? this.onlinePurchases : onlinePurchases,
                international == null ? this.international : international);
    }

    @Override
    public String toString() {
        return "Card[id=" + id + ", type=" + type + ", last4=" + last4 + "]"; // sin titular
    }
}
