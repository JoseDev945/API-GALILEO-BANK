package com.galileobank.cards.infrastructure;

import com.galileobank.cards.application.IssueDebitCardUseCase;
import com.galileobank.identity.events.UserActivated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Al activarse un cliente se le emite su tarjeta de débito. Solo conoce el evento público de identidad. */
@Component
class UserActivatedCardListener {

    private final IssueDebitCardUseCase issueDebitCard;

    UserActivatedCardListener(IssueDebitCardUseCase issueDebitCard) {
        this.issueDebitCard = issueDebitCard;
    }

    @EventListener
    void on(UserActivated event) {
        issueDebitCard.execute(event.userId());
    }
}
