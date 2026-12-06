package com.galileobank.accounts.infrastructure;

import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
}
