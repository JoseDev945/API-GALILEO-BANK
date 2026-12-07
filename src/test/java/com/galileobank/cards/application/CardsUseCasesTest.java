package com.galileobank.cards.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardNetwork;
import com.galileobank.cards.domain.CardType;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CardsUseCasesTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final UUID CARD_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000c1");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);

    private final CardRepository cards = mock(CardRepository.class);
    private final HolderNameProvider holders = mock(HolderNameProvider.class);
    private final CardLast4Generator last4s = mock(CardLast4Generator.class);

    private static Card debit(UUID owner) {
        return Card.issueDebit(CARD_ID, owner, CardNetwork.VISA, "4821", "ANA MORALES", YearMonth.of(2031, 12));
    }

    @Test
    void emiteLaTarjetaDeDebitoVisaConElNombreDelClienteYCincoAnosDeVigencia() {
        when(cards.existsByOwnerAndType(ANA, CardType.DEBITO)).thenReturn(false);
        when(holders.holderNameOf(ANA)).thenReturn("ANA MORALES");
        when(last4s.next()).thenReturn("4821");

        new IssueDebitCardUseCase(cards, holders, last4s, () -> CARD_ID, CLOCK).execute(ANA);

        ArgumentCaptor<Card> saved = ArgumentCaptor.forClass(Card.class);
        verify(cards).save(saved.capture());
        Card card = saved.getValue();
        assertThat(card.id()).isEqualTo(CARD_ID);
        assertThat(card.ownerId()).isEqualTo(ANA);
        assertThat(card.type()).isEqualTo(CardType.DEBITO);
        assertThat(card.network()).isEqualTo(CardNetwork.VISA);
        assertThat(card.last4()).isEqualTo("4821");
        assertThat(card.holderName()).isEqualTo("ANA MORALES");
        assertThat(card.expires()).isEqualTo(YearMonth.of(2031, 12));
    }

    @Test
    void emitirEsIdempotenteSiElEventoLlegaDosVeces() {
        when(cards.existsByOwnerAndType(ANA, CardType.DEBITO)).thenReturn(true);

        new IssueDebitCardUseCase(cards, holders, last4s, () -> CARD_ID, CLOCK).execute(ANA);

        verify(cards, never()).save(any());
    }

    @Test
    void listaLasTarjetasDelClienteDelToken() {
        when(cards.findByOwner(ANA)).thenReturn(List.of(debit(ANA)));

        assertThat(new ListCardsUseCase(cards).execute(ANA)).containsExactly(debit(ANA));
    }

    @Test
    @SuppressWarnings("unchecked")
    void cambiaLosInterruptoresDeUnaTarjetaPropia() {
        when(cards.findById(CARD_ID)).thenReturn(Optional.of(debit(ANA)));
        when(cards.update(any(), any())).thenAnswer(inv -> ((UnaryOperator<Card>) inv.getArgument(1)).apply(debit(ANA)));

        Card result = new UpdateCardSettingsUseCase(cards).execute(ANA, CARD_ID, true, null, true);

        assertThat(result.blocked()).isTrue();
        assertThat(result.onlinePurchases()).isTrue(); // no se envió: queda como estaba
        assertThat(result.international()).isTrue();
    }

    @Test
    void unaTarjetaAjenaOInexistenteResponde404SinCambiarNada() {
        when(cards.findById(CARD_ID)).thenReturn(Optional.of(debit(ANA)));
        when(cards.findById(UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000c2"))).thenReturn(Optional.empty());
        var useCase = new UpdateCardSettingsUseCase(cards);

        assertThatThrownBy(() -> useCase.execute(LUIS, CARD_ID, true, null, null))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.code()).isEqualTo("TARJETA_NO_ENCONTRADA"));
        assertThatThrownBy(() -> useCase.execute(ANA, UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000c2"), true, null, null))
                .isInstanceOf(NotFoundException.class);
        verify(cards, never()).update(any(), any());
    }
}
