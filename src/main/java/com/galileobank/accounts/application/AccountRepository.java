package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta productos. */
public interface AccountRepository {

    void save(Account account);

    /** Productos del cliente, en el orden en que los abrió. */
    List<Account> findByOwner(UUID ownerId);

    boolean existsByOwnerAndType(UUID ownerId, AccountType type);

    boolean existsByNumber(String number);
}
