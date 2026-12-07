package com.galileobank.cards.application;

import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardNetwork;
import com.galileobank.cards.domain.CardType;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Caso de uso: emite la tarjeta de débito de un cliente recién activado.
 *
 * <p>Es <b>idempotente</b>: si el evento llega dos veces no se emite una segunda tarjeta.
 */
public class IssueDebitCardUseCase {

    /** Años de vigencia de una tarjeta nueva. */
    private static final int VALID_YEARS = 5;

    private final CardRepository cards;
    private final HolderNameProvider holders;
    private final CardLast4Generator last4s;
    private final IdGenerator ids;
    private final Clock clock;

    public IssueDebitCardUseCase(
            CardRepository cards, HolderNameProvider holders, CardLast4Generator last4s, IdGenerator ids, Clock clock) {
        this.cards = cards;
        this.holders = holders;
        this.last4s = last4s;
        this.ids = ids;
        this.clock = clock;
    }

    public void execute(UUID ownerId) {
        if (cards.existsByOwnerAndType(ownerId, CardType.DEBITO)) {
            return;
        }
        YearMonth expires = YearMonth.now(clock.withZone(ZoneOffset.UTC)).plusYears(VALID_YEARS);
        cards.save(Card.issueDebit(ids.next(), ownerId, CardNetwork.VISA, last4s.next(),
                holders.holderNameOf(ownerId), expires));
    }
}
