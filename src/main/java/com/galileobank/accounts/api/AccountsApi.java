package com.galileobank.accounts.api;

import com.galileobank.shared.domain.Money;
import java.util.UUID;

/**
 * API publicada del módulo de cuentas: lo <b>único</b> que los demás módulos (transferencias, pagos,
 * préstamos…) pueden usar de {@code accounts}. Sus casos de uso, su dominio y sus adaptadores son privados;
 * una prueba de ArchUnit lo hace cumplir en cada build.
 *
 * <p>Se publica como interfaz con tipos propios (sin entidades del dominio) para que, si {@code accounts}
 * se separa algún día como microservicio, solo cambie quién implementa esta interfaz (un cliente remoto en
 * vez del caso de uso local) y los consumidores queden intactos. Todo lo que exige respuesta inmediata
 * (saldo suficiente, cuenta válida) vive aquí; lo que solo reacciona a algo ya ocurrido va por eventos.
 */
public interface AccountsApi {

    /** A dónde va el dinero. */
    sealed interface Target {

        /** Otra cuenta del mismo cliente, por su id. */
        record OwnAccount(UUID accountId) implements Target {
        }

        /** Cuenta de otro cliente de Galileo BANK, por su número completo de 10 dígitos. */
        record AccountNumber(String number) implements Target {
        }

        /** Otro banco: el dinero sale de Galileo BANK y no se acredita a ninguna cuenta nuestra. */
        record OtherBank() implements Target {
        }
    }

    /** La cuenta que recibió el dinero; solo existe si el destino es de Galileo BANK. */
    record Credited(UUID ownerId, UUID accountId, String last4, String name) {
    }

    /** Resultado del movimiento de fondos. {@code credited} es nulo si el dinero salió a otro banco. */
    record Result(
            UUID fromAccountId, String fromLast4, String fromName, Money fromBalance, Credited credited) {
    }

    /**
     * Mueve dinero desde una cuenta de depósito del cliente hacia otra cuenta (propia o de un tercero) o hacia
     * otro banco. Quien llama decide la comisión y el concepto; {@code accounts} protege el saldo: primero
     * debita el origen y solo después acredita el destino.
     *
     * @param amount lo que recibe el destino (mayor que cero)
     * @param fee    comisión que paga el cliente además del monto (cero o más)
     */
    Result moveFunds(UUID ownerId, UUID fromAccountId, Target target, Money amount, Money fee);

    /**
     * Acredita dinero que llegó de fuera del banco (ventanilla, cajero, red interbancaria) a una cuenta de
     * depósito. Es solo para canales internos: no hay endpoint público que lo exponga, porque acuñar saldo no puede
     * estar al alcance de un cliente. Falla con `CUENTA_NO_ENCONTRADA` o `CUENTA_DEPOSITO_INVALIDA` (tarjeta).
     *
     * @param concept cómo se le muestra al cliente en su estado de cuenta; si es nulo o vacío, «Depósito»
     */
    void deposit(UUID accountId, Money amount, String concept);
}
