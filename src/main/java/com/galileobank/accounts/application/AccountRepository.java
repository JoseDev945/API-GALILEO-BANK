package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Puerto de salida: cómo el módulo guarda y consulta productos. */
public interface AccountRepository {

    void save(Account account);

    /** Productos del cliente, en el orden en que los abrió. */
    List<Account> findByOwner(UUID ownerId);

    boolean existsByOwnerAndType(UUID ownerId, AccountType type);

    boolean existsByNumber(String number);

    Optional<Account> findById(UUID id);

    Optional<Account> findByNumber(String number);

    /**
     * Cambia una cuenta de forma <b>atómica</b>: la lectura, el cambio y el guardado ocurren sin que otra
     * operación se cuele en medio. Es la única garantía real de que dos transferencias simultáneas no gasten
     * el mismo saldo dos veces (misma idea que {@code UserRepository.add}). Si {@code change} lanza una
     * excepción (p. ej. saldo insuficiente) la cuenta queda intacta y la excepción se propaga. El adaptador de
     * SQL Server debe apoyarse en una transacción o en un {@code UPDATE ... WHERE saldo >= monto}.
     *
     * @throws com.galileobank.shared.domain.NotFoundException {@code CUENTA_NO_ENCONTRADA} si no existe
     */
    Account update(UUID accountId, UnaryOperator<Account> change);
}
