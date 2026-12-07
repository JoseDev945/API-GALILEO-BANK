package com.galileobank.cards.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.cards.application.IssueDebitCardUseCase;
import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardNetwork;
import com.galileobank.cards.domain.CardType;
import com.galileobank.identity.application.GetHolderNameUseCase;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Instant;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class CardsInfrastructureTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");

    private final InMemoryCardRepository repository = new InMemoryCardRepository();

    private static Card card(UUID owner, String last4) {
        return Card.issueDebit(UUID.randomUUID(), owner, CardNetwork.VISA, last4, "ANA MORALES", YearMonth.of(2031, 12));
    }

    @Test
    void devuelveSoloLasTarjetasDelClienteEnElOrdenDeEmision() {
        Card primera = card(ANA, "1111");
        Card segunda = card(ANA, "2222");
        Card tercera = card(ANA, "3333");
        repository.save(primera);
        repository.save(segunda);
        repository.save(tercera);
        repository.save(card(LUIS, "9999"));
        repository.save(primera); // guardar de nuevo no la cambia de lugar

        assertThat(repository.findByOwner(ANA)).containsExactly(primera, segunda, tercera);
        assertThat(repository.findByOwner(UUID.randomUUID())).isEmpty();
    }

    @Test
    void buscaPorIdYSabeSiHayUnTipo() {
        Card card = card(ANA, "1111");
        repository.save(card);

        assertThat(repository.findById(card.id())).contains(card);
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
        assertThat(repository.existsByOwnerAndType(ANA, CardType.DEBITO)).isTrue();
        assertThat(repository.existsByOwnerAndType(ANA, CardType.CREDITO)).isFalse();
        assertThat(repository.existsByOwnerAndType(LUIS, CardType.DEBITO)).isFalse();
    }

    @Test
    void updateCambiaLaTarjetaYUnaInexistenteEsNotFound() {
        Card card = card(ANA, "1111");
        repository.save(card);

        assertThat(repository.update(card.id(), c -> c.withSettings(true, null, null)).blocked()).isTrue();
        assertThat(repository.findById(card.id()).orElseThrow().blocked()).isTrue();
        assertThatThrownBy(() -> repository.update(UUID.randomUUID(), c -> c))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.code()).isEqualTo("TARJETA_NO_ENCONTRADA"));
    }

    @Test
    void dosCambiosSimultaneosDeInterruptoresDistintosNoSePisan() throws Exception {
        // Si la lectura y el guardado no fueran atómicos, un cambio podría perder al otro.
        for (int vuelta = 0; vuelta < 200; vuelta++) {
            InMemoryCardRepository repo = new InMemoryCardRepository();
            Card card = card(ANA, "1111");
            repo.save(card);
            CountDownLatch salida = new CountDownLatch(1);

            try (var pool = Executors.newFixedThreadPool(2)) {
                pool.submit(() -> {
                    salida.await();
                    return repo.update(card.id(), c -> c.withSettings(true, null, null));
                });
                pool.submit(() -> {
                    salida.await();
                    return repo.update(card.id(), c -> c.withSettings(null, null, true));
                });
                salida.countDown();
            }

            Card result = repo.findById(card.id()).orElseThrow();
            assertThat(result.blocked()).as("vuelta %d", vuelta).isTrue();
            assertThat(result.international()).as("vuelta %d", vuelta).isTrue();
        }
    }

    @Test
    void losUltimos4SonCuatroDigitosYVarian() {
        SecureRandomCardLast4Generator generator = new SecureRandomCardLast4Generator();
        Set<String> vistos = new HashSet<>();

        for (int i = 0; i < 500; i++) {
            String last4 = generator.next();
            assertThat(last4).matches("\\d{4}");
            vistos.add(last4);
        }

        assertThat(vistos.size()).isGreaterThan(300);
    }

    @Test
    void alActivarseUnClienteSeLeEmiteSuTarjetaDeDebito() {
        IssueDebitCardUseCase issue = mock(IssueDebitCardUseCase.class);

        new UserActivatedCardListener(issue).on(new UserActivated(ANA, Instant.now()));

        verify(issue).execute(ANA);
    }

    @Test
    void elNombreDelTitularSePideAIdentidadPorSuCasoDeUso() {
        GetHolderNameUseCase holderName = mock(GetHolderNameUseCase.class);
        when(holderName.execute(ANA)).thenReturn("ANA MORALES");

        assertThat(new IdentityHolderNameProvider(holderName).holderNameOf(ANA)).isEqualTo("ANA MORALES");
    }
}
