package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Repositorio de mentira, en memoria y de un solo hilo, solo para probar el caso de uso. */
final class FakeAccounts implements AccountRepository {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

    private final Map<UUID, Account> byId = new HashMap<>();

    Account add(UUID owner, AccountType type, String number, String balance) {
        Account account = new Account(UUID.randomUUID(), owner, type, number, Money.of(balance), NOW);
        byId.put(account.id(), account);
        return account;
    }

    @Override
    public void save(Account account) {
        byId.put(account.id(), account);
    }

    @Override
    public List<Account> findByOwner(UUID ownerId) {
        return new ArrayList<>(byId.values().stream().filter(a -> a.ownerId().equals(ownerId)).toList());
    }

    @Override
    public boolean existsByOwnerAndType(UUID ownerId, AccountType type) {
        return byId.values().stream().anyMatch(a -> a.ownerId().equals(ownerId) && a.type() == type);
    }

    @Override
    public boolean existsByNumber(String number) {
        return findByNumber(number).isPresent();
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Optional<Account> findByNumber(String number) {
        return byId.values().stream().filter(a -> a.number().equals(number)).findFirst();
    }

    @Override
    public Account update(UUID accountId, UnaryOperator<Account> change) {
        Account current = byId.get(accountId);
        if (current == null) {
            throw new NotFoundException("CUENTA_NO_ENCONTRADA", "No encontramos la cuenta.");
        }
        Account updated = change.apply(current);
        byId.put(accountId, updated);
        return updated;
    }
}
