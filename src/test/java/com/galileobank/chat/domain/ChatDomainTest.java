package com.galileobank.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatDomainTest {

    private static final UUID LOW = new UUID(0, 1);
    private static final UUID HIGH = new UUID(0, 2);
    private static final UUID CONVERSATION = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    @Test
    void laPejaSeReconoceIgualEnAmbosSentidos() {
        Conversation a = Conversation.between(CONVERSATION, HIGH, LOW);
        Conversation b = Conversation.between(CONVERSATION, LOW, HIGH);

        assertThat(a).isEqualTo(b);
        assertThat(a.memberA()).isEqualTo(LOW);
        assertThat(a.otherThan(LOW)).isEqualTo(HIGH);
        assertThat(a.otherThan(HIGH)).isEqualTo(LOW);
        assertThat(a.hasMember(LOW)).isTrue();
        assertThat(a.hasMember(UUID.randomUUID())).isFalse();
    }

    @Test
    void noHayConversacionConUnoMismoNiConDesconocidos() {
        assertThatThrownBy(() -> Conversation.between(CONVERSATION, LOW, LOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Conversation(CONVERSATION, HIGH, LOW, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Conversation(CONVERSATION, LOW, HIGH, -1, 0)).isInstanceOf(IllegalArgumentException.class);
        Conversation c = Conversation.between(CONVERSATION, LOW, HIGH);
        assertThatThrownBy(() -> c.otherThan(UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> c.lastReadBy(UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lasLecturasSonDeCadaMiembroYNuncaRetroceden() {
        Conversation c = Conversation.between(CONVERSATION, LOW, HIGH);

        Conversation low5 = c.markRead(LOW, 5);
        assertThat(low5.lastReadBy(LOW)).isEqualTo(5);
        assertThat(low5.lastReadBy(HIGH)).isZero();
        assertThat(low5.markRead(LOW, 3)).isSameAs(low5); // no retrocede
        assertThat(low5.markRead(HIGH, 2).lastReadBy(HIGH)).isEqualTo(2);
        assertThat(low5.markRead(HIGH, 2).lastReadBy(LOW)).isEqualTo(5);
    }

    @Test
    void unMensajeDeTextoSeLimpiaYNoAceptaVacioNiExcesos() {
        Message m = Message.text(UUID.randomUUID(), CONVERSATION, LOW, "  hola  ", NOW);

        assertThat(m.text()).isEqualTo("hola");
        assertThat(m.kind()).isEqualTo(Message.Kind.TEXT);
        assertThat(m.seq()).isZero();
        assertThat(m.withSeq(7).seq()).isEqualTo(7);
        assertThatThrownBy(() -> Message.text(UUID.randomUUID(), CONVERSATION, LOW, "   ", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Message.text(UUID.randomUUID(), CONVERSATION, LOW, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Message.text(UUID.randomUUID(), CONVERSATION, LOW, "x".repeat(1001), NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Message.text(UUID.randomUUID(), CONVERSATION, LOW, "x".repeat(1000), NOW).text()).hasSize(1000);
    }

    @Test
    void laTarjetaDeTransferenciaNecesitaMontoPositivoYCuenta() {
        Message m = Message.transfer(UUID.randomUUID(), CONVERSATION, LOW, Money.of("50"), "Cuenta •••• 1", NOW);

        assertThat(m.kind()).isEqualTo(Message.Kind.TRANSFER);
        assertThat(m.amount()).isEqualTo(Money.of("50"));
        assertThat(m.text()).isNull();
        assertThatThrownBy(() -> Message.transfer(UUID.randomUUID(), CONVERSATION, LOW, Money.ZERO, "x", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Message.transfer(UUID.randomUUID(), CONVERSATION, LOW, null, "x", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Message.transfer(UUID.randomUUID(), CONVERSATION, LOW, Money.of("1"), null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Message(UUID.randomUUID(), CONVERSATION, -1, LOW, Message.Kind.TEXT, "a", null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
