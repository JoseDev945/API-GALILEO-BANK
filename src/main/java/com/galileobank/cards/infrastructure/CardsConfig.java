package com.galileobank.cards.infrastructure;

import com.galileobank.cards.application.CardLast4Generator;
import com.galileobank.cards.application.CardRepository;
import com.galileobank.cards.application.HolderNameProvider;
import com.galileobank.cards.application.IssueDebitCardUseCase;
import com.galileobank.cards.application.ListCardsUseCase;
import com.galileobank.cards.application.UpdateCardSettingsUseCase;
import com.galileobank.identity.application.GetHolderNameUseCase;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de tarjetas: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class CardsConfig {

    @Bean
    CardLast4Generator cardLast4Generator() {
        return new SecureRandomCardLast4Generator();
    }

    @Bean
    HolderNameProvider holderNameProvider(GetHolderNameUseCase holderName) {
        return new IdentityHolderNameProvider(holderName);
    }

    @Bean
    IssueDebitCardUseCase issueDebitCardUseCase(
            CardRepository cards, HolderNameProvider holders, CardLast4Generator last4s, IdGenerator ids, Clock clock) {
        return new IssueDebitCardUseCase(cards, holders, last4s, ids, clock);
    }

    @Bean
    ListCardsUseCase listCardsUseCase(CardRepository cards) {
        return new ListCardsUseCase(cards);
    }

    @Bean
    UpdateCardSettingsUseCase updateCardSettingsUseCase(CardRepository cards) {
        return new UpdateCardSettingsUseCase(cards);
    }
}
