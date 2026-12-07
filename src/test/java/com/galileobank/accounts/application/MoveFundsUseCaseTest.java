package com.galileobank.accounts.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.accounts.application.MoveFundsUseCase.Target;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.BusinessRuleException;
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
import org.junit.jupiter.api.Test;

class MoveFundsUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");
    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");

    private final FakeAccounts accounts = new FakeAccounts();
    private final MoveFundsUseCase moveFunds = new MoveFundsUseCase(accounts);

    private Account ahorrosDeAna = accounts.add(ANA, AccountType.AHORROS, "1111111111", "100.00");
    private Account corrienteDeAna = accounts.add(ANA, AccountType.CORRIENTE, "2222222222", "5.00");
    private Account tarjetaDeAna = accounts.add(ANA, AccountType.TARJETA, "3333333333", "2800.00");
    private Account ahorrosDeLuis = accounts.add(LUIS, AccountType.AHORROS, "4444444444", "0.00");

    private static void assertCode(Throwable error, String code) {
        assertThat(error).isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    private Money balanceOf(Account account) {
        return accounts.findById(account.id()).orElseThrow().balance();
    }

    @Test
    void entreCuentasPropiasDebitaElOrigenYAcreditaElDestino() {
        var result = moveFunds.execute(ANA, ahorrosDeAna.id(), new Target.OwnAccount(corrienteDeAna.id()),
                Money.of("40.00"), Money.ZERO);

        assertThat(balanceOf(ahorrosDeAna)).isEqualTo(Money.of("60.00"));
        assertThat(balanceOf(corrienteDeAna)).isEqualTo(Money.of("45.00"));
        assertThat(result.fromBalance()).isEqualTo(Money.of("60.00"));
        assertThat(result.fromLast4()).isEqualTo("1111");
        assertThat(result.credited().accountId()).isEqualTo(corrienteDeAna.id());
        assertThat(result.credited().ownerId()).isEqualTo(ANA);
        assertThat(result.credited().last4()).isEqualTo("2222");
    }

    @Test
    void aUnTerceroPorNumeroDeCuentaAcreditaAlOtroCliente() {
        var result = moveFunds.execute(ANA, ahorrosDeAna.id(), new Target.AccountNumber("4444444444"),
                Money.of("25.00"), Money.ZERO);

        assertThat(balanceOf(ahorrosDeLuis)).isEqualTo(Money.of("25.00"));
        assertThat(result.credited().ownerId()).isEqualTo(LUIS);
        assertThat(result.credited().last4()).isEqualTo("4444");
    }

    @Test
    void aOtroBancoSoloDebitaMontoMasComisionYNoAcreditaNada() {
        var result = moveFunds.execute(ANA, ahorrosDeAna.id(), new Target.OtherBank(), Money.of("10.00"),
                Money.of("0.25"));

        assertThat(balanceOf(ahorrosDeAna)).isEqualTo(Money.of("89.75"));
        assertThat(result.credited()).isNull();
    }

    @Test
    void sinSaldoParaMontoMasComisionNoSeMueveNada() {
        assertThatThrownBy(() -> moveFunds.execute(ANA, ahorrosDeAna.id(), new Target.OtherBank(),
                Money.of("100.00"), Money.of("0.25"))).satisfies(e -> assertCode(e, "SALDO_INSUFICIENTE"));

        assertThat(balanceOf(ahorrosDeAna)).isEqualTo(Money.of("100.00"));
    }

    @Test
    void elOrigenDebeSerUnaCuentaDeDepositoDelMismoCliente() {
        Target destino = new Target.AccountNumber("4444444444");
        Money uno = Money.of("1");

        assertThatThrownBy(() -> moveFunds.execute(LUIS, ahorrosDeAna.id(), destino, uno, Money.ZERO))
                .satisfies(e -> assertCode(e, "CUENTA_ORIGEN_INVALIDA")); // cuenta de otro cliente
        assertThatThrownBy(() -> moveFunds.execute(ANA, tarjetaDeAna.id(), destino, uno, Money.ZERO))
                .satisfies(e -> assertCode(e, "CUENTA_ORIGEN_INVALIDA")); // tarjeta de crédito
        assertThatThrownBy(() -> moveFunds.execute(ANA, UUID.randomUUID(), destino, uno, Money.ZERO))
                .satisfies(e -> assertCode(e, "CUENTA_ORIGEN_INVALIDA")); // no existe

        assertThat(balanceOf(ahorrosDeLuis)).isEqualTo(Money.ZERO);
    }

    @Test
    void todoDestinoInvalidoDaElMismoErrorYNoSeDebitaNada() {
        Money uno = Money.of("1");
        List<Target> invalidos = List.of(
                new Target.OwnAccount(ahorrosDeAna.id()),     // la misma cuenta de origen
                new Target.OwnAccount(ahorrosDeLuis.id()),    // propia: pero es de otro cliente
                new Target.OwnAccount(tarjetaDeAna.id()),     // una tarjeta no recibe transferencias
                new Target.OwnAccount(UUID.randomUUID()),     // no existe
                new Target.AccountNumber("3333333333"),       // número de una tarjeta
                new Target.AccountNumber("1111111111"),       // número de la propia cuenta de origen
                new Target.AccountNumber("9999999999"));      // número inexistente

        for (Target destino : invalidos) {
            assertThatThrownBy(() -> moveFunds.execute(ANA, ahorrosDeAna.id(), destino, uno, Money.ZERO))
                    .satisfies(e -> assertCode(e, "DESTINO_NO_VALIDO"));
        }
        assertThat(balanceOf(ahorrosDeAna)).isEqualTo(Money.of("100.00"));
    }

    @Test
    void rechazaMontoNoPositivoOComisionNegativa() {
        Target otro = new Target.OtherBank();

        assertThatThrownBy(() -> moveFunds.execute(ANA, ahorrosDeAna.id(), otro, Money.ZERO, Money.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> moveFunds.execute(ANA, ahorrosDeAna.id(), otro, Money.of("1"), Money.of("-0.25")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> moveFunds.execute(ANA, ahorrosDeAna.id(), otro, null, Money.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(balanceOf(ahorrosDeAna)).isEqualTo(Money.of("100.00"));
    }

    /** Repositorio de mentira, en memoria y de un solo hilo, solo para probar el caso de uso. */
    private static final class FakeAccounts implements AccountRepository {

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
}
