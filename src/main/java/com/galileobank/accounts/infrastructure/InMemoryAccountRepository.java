package com.galileobank.accounts.infrastructure;

import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.NotFoundException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryAccountRepository implements AccountRepository {

    private final Map<UUID, Account> accounts = new ConcurrentHashMap<>();

    @Override
    public void save(Account account) {
        accounts.put(account.id(), account);
    }

    @Override
    public List<Account> findByOwner(UUID ownerId) {
        return accounts.values().stream()
                .filter(a -> a.ownerId().equals(ownerId))
                .sorted(Comparator.comparing(Account::openedAt).thenComparing(a -> a.type().ordinal()))
                .toList();
    }

    @Override
    public boolean existsByOwnerAndType(UUID ownerId, AccountType type) {
        return accounts.values().stream().anyMatch(a -> a.ownerId().equals(ownerId) && a.type() == type);
    }

    @Override
    public boolean existsByNumber(String number) {
        return accounts.values().stream().anyMatch(a -> a.number().equals(number));
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return Optional.ofNullable(accounts.get(id));
    }

    @Override
    public Optional<Account> findByNumber(String number) {
        return accounts.values().stream().filter(a -> a.number().equals(number)).findFirst();
    }

    @Override
    public Account update(UUID accountId, UnaryOperator<Account> change) {
        // compute es atómico por clave: si change lanza, el valor anterior se conserva.
        Account updated = accounts.computeIfPresent(accountId, (id, current) -> change.apply(current));
        if (updated == null) {
            throw new NotFoundException("CUENTA_NO_ENCONTRADA", "No encontramos la cuenta.");
        }
        return updated;
    }
}
