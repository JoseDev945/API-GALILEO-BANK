package com.galileobank.accounts.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.galileobank.accounts.application.OpenSavingsAccountUseCase;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.identity.events.UserActivated;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class AccountsInfrastructureTest {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");
    private final InMemoryAccountRepository repository = new InMemoryAccountRepository();

    private static Account account(UUID owner, AccountType type, String number, Instant openedAt) {
        return Account.open(UUID.randomUUID(), owner, type, number, openedAt);
    }

    @Test
    void devuelveSoloLosProductosDelClienteEnElOrdenEnQueLosAbrio() {
        UUID ana = UUID.randomUUID();
        UUID otro = UUID.randomUUID();
        Account segunda = account(ana, AccountType.CORRIENTE, "2222222222", NOW.plusSeconds(60));
        Account primera = account(ana, AccountType.AHORROS, "1111111111", NOW);
        repository.save(segunda);
        repository.save(primera);
        repository.save(account(otro, AccountType.AHORROS, "3333333333", NOW));

        assertThat(repository.findByOwner(ana)).containsExactly(primera, segunda);
        assertThat(repository.findByOwner(UUID.randomUUID())).isEmpty();
    }

    @Test
    void sabeSiUnClienteYaTieneUnTipoDeProductoYSiUnNumeroEstaUsado() {
        UUID ana = UUID.randomUUID();
        repository.save(account(ana, AccountType.AHORROS, "1111111111", NOW));

        assertThat(repository.existsByOwnerAndType(ana, AccountType.AHORROS)).isTrue();
        assertThat(repository.existsByOwnerAndType(ana, AccountType.CORRIENTE)).isFalse();
        assertThat(repository.existsByOwnerAndType(UUID.randomUUID(), AccountType.AHORROS)).isFalse();
        assertThat(repository.existsByNumber("1111111111")).isTrue();
        assertThat(repository.existsByNumber("9999999999")).isFalse();
    }

    @Test
    void generaNumerosDe10DigitosSinCeroInicialYVariados() {
        SecureRandomAccountNumberGenerator generator = new SecureRandomAccountNumberGenerator();
        Set<String> vistos = new HashSet<>();

        for (int i = 0; i < 500; i++) {
            String number = generator.next();
            assertThat(number).matches("[1-9]\\d{9}");
            vistos.add(number);
        }

        assertThat(vistos.size()).isGreaterThan(490); // no son consecutivos ni repetidos
    }

    @Test
    void alActivarseUnClienteSeAbreSuCuentaDeAhorros() {
        OpenSavingsAccountUseCase openSavings = Mockito.mock(OpenSavingsAccountUseCase.class);
        UUID userId = UUID.randomUUID();

        new UserActivatedListener(openSavings).on(new UserActivated(userId, NOW));

        verify(openSavings).execute(userId);
    }
}
