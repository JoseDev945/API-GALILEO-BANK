package com.galileobank.cards.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.Money;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CardTest {

    private static final YearMonth EXPIRES = YearMonth.of(2031, 12);

    private static Card debit() {
        return Card.issueDebit(UUID.randomUUID(), UUID.randomUUID(), CardNetwork.VISA, "4821", "  ANA MORALES ", EXPIRES);
    }

    @Test
    void unaTarjetaDeDebitoNuevaNaceActivaConComprasEnLineaYSinUsoInternacional() {
        Card card = debit();

        assertThat(card.type()).isEqualTo(CardType.DEBITO);
        assertThat(card.type().code()).isEqualTo("debito");
        assertThat(card.blocked()).isFalse();
        assertThat(card.onlinePurchases()).isTrue();
        assertThat(card.international()).isFalse();
        assertThat(card.creditLimit()).isNull();
        assertThat(card.available()).isNull();
        assertThat(card.holderName()).isEqualTo("ANA MORALES");
    }

    @Test
    void withSettingsCambiaSoloLoQueSeEnvia() {
        Card original = debit();

        Card blocked = original.withSettings(true, null, null);
        Card changed = blocked.withSettings(null, false, true);

        assertThat(blocked.blocked()).isTrue();
        assertThat(blocked.onlinePurchases()).isTrue();
        assertThat(changed.blocked()).isTrue();
        assertThat(changed.onlinePurchases()).isFalse();
        assertThat(changed.international()).isTrue();
        assertThat(original.blocked()).isFalse(); // la original no cambia
        assertThat(changed.id()).isEqualTo(original.id());
        assertThat(changed.last4()).isEqualTo("4821");
    }

    @Test
    void soloElCreditoLlevaLimiteYDisponibleYLosDos() {
        UUID id = UUID.randomUUID();
        Card credit = new Card(id, id, CardType.CREDITO, CardNetwork.MASTERCARD, "7710", "ANA MORALES", EXPIRES,
                Money.of("5000"), Money.of("2800"), false, true, true);
        assertThat(credit.creditLimit()).isEqualTo(Money.of("5000.00"));

        assertThatThrownBy(() -> new Card(id, id, CardType.CREDITO, CardNetwork.VISA, "7710", "A", EXPIRES,
                null, null, false, true, true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Card(id, id, CardType.CREDITO, CardNetwork.VISA, "7710", "A", EXPIRES,
                Money.of("1"), null, false, true, true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Card(id, id, CardType.DEBITO, CardNetwork.VISA, "4821", "A", EXPIRES,
                Money.of("1"), Money.of("1"), false, true, true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Card(id, id, CardType.DEBITO, CardNetwork.VISA, "4821", "A", EXPIRES,
                null, Money.of("1"), false, true, true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaDatosInvalidos() {
        UUID id = UUID.randomUUID();
        for (String last4 : new String[] {null, "", "123", "12345", "12a4"}) {
            assertThatThrownBy(() -> Card.issueDebit(id, id, CardNetwork.VISA, last4, "ANA", EXPIRES))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> Card.issueDebit(id, id, CardNetwork.VISA, "4821", "  ", EXPIRES))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Card.issueDebit(id, id, CardNetwork.VISA, "4821", null, EXPIRES))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Card.issueDebit(null, id, CardNetwork.VISA, "4821", "A", EXPIRES))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Card.issueDebit(id, null, CardNetwork.VISA, "4821", "A", EXPIRES))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Card.issueDebit(id, id, null, "4821", "A", EXPIRES))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Card.issueDebit(id, id, CardNetwork.VISA, "4821", "A", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void elToStringNoIncluyeElTitular() {
        assertThat(debit().toString()).contains("4821").doesNotContain("ANA").doesNotContain("MORALES");
    }
}
