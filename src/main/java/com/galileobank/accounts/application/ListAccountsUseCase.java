package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.Account;
import java.util.List;
import java.util.UUID;

/** Caso de uso: los productos del cliente para la pantalla de inicio. */
public class ListAccountsUseCase {

    private final AccountRepository accounts;

    public ListAccountsUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Solo devuelve productos del cliente indicado: el id sale del token, nunca de la petición. */
    public List<Account> execute(UUID ownerId) {
        return accounts.findByOwner(ownerId);
    }
}
