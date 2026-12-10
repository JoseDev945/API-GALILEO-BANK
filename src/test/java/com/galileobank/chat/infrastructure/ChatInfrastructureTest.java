package com.galileobank.chat.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.galileobank.chat.application.RecordTransferMessageUseCase;
import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.events.TransferCompleted;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class ChatInfrastructureTest {

    private static final UUID ANA = new UUID(0, 1);
    private static final UUID LUIS = new UUID(0, 2);
    private static final Instant T0 = Instant.parse("2026-12-06T15:00:00Z");

    private final InMemoryChatRepository repository = new InMemoryChatRepository();

    private Message text(UUID conversation, UUID sender, String text) {
        return Message.text(UUID.randomUUID(), conversation, sender, text, T0);
    }

    @Test
    void laParejaTieneUnaSolaConversacionSinImportarQuienLaInicia() {
        Conversation first = repository.findOrCreate(ANA, LUIS, UUID::randomUUID);
        Conversation again = repository.findOrCreate(LUIS, ANA, UUID::randomUUID);

        assertThat(again).isEqualTo(first);
        assertThat(repository.findById(first.id())).contains(first);
        assertThat(repository.findByMember(ANA)).containsExactly(first);
        assertThat(repository.findByMember(LUIS)).containsExactly(first);
        assertThat(repository.findByMember(UUID.randomUUID())).isEmpty();
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void losMensajesSeNumeranDesdeUnoYSeConsultanPorUltimosOPorLosPosterioresA() {
        UUID c = repository.findOrCreate(ANA, LUIS, UUID::randomUUID).id();
        assertThat(repository.findLast(c)).isEmpty();
        for (int i = 1; i <= 5; i++) {
            assertThat(repository.append(text(c, ANA, "m" + i)).seq()).isEqualTo(i);
        }

        assertThat(repository.findLast(c).orElseThrow().text()).isEqualTo("m5");
        assertThat(repository.findLatest(c, 3)).extracting(Message::text).containsExactly("m3", "m4", "m5");
        assertThat(repository.findLatest(c, 50)).hasSize(5);
        assertThat(repository.findAfter(c, 2, 50)).extracting(Message::text).containsExactly("m3", "m4", "m5");
        assertThat(repository.findAfter(c, 2, 2)).extracting(Message::text).containsExactly("m3", "m4");
        assertThat(repository.findAfter(c, 5, 50)).isEmpty();
        assertThat(repository.findLatest(UUID.randomUUID(), 5)).isEmpty();
        assertThatThrownBy(() -> repository.append(text(UUID.randomUUID(), ANA, "x")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void losNoLeidosSonLosDeLaOtraPersonaPosterioresAlUltimoVisto() {
        UUID c = repository.findOrCreate(ANA, LUIS, UUID::randomUUID).id();
        repository.append(text(c, ANA, "1"));
        repository.append(text(c, ANA, "2"));
        repository.append(text(c, LUIS, "3"));

        assertThat(repository.countUnread(c, LUIS)).isEqualTo(2); // los de Ana
        assertThat(repository.countUnread(c, ANA)).isEqualTo(1);  // el de Luis
        repository.markRead(c, LUIS, 2);
        assertThat(repository.countUnread(c, LUIS)).isZero();
        repository.append(text(c, ANA, "4"));
        assertThat(repository.countUnread(c, LUIS)).isEqualTo(1);
        repository.markRead(c, LUIS, 1); // no retrocede
        assertThat(repository.countUnread(c, LUIS)).isEqualTo(1);
        assertThat(repository.countUnread(UUID.randomUUID(), LUIS)).isZero();
        repository.markRead(UUID.randomUUID(), LUIS, 9); // chat inexistente: no hace nada
    }

    @Test
    void conVariosHilosNoSeCreanDosConversacionesNiSeRepiteUnNumero() throws Exception {
        var pool = Executors.newFixedThreadPool(8);
        var salida = new CountDownLatch(1);
        Set<UUID> conversaciones = java.util.concurrent.ConcurrentHashMap.newKeySet();
        try {
            List<Future<?>> tareas = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                UUID quien = i % 2 == 0 ? ANA : LUIS;
                UUID otro = i % 2 == 0 ? LUIS : ANA;
                tareas.add(pool.submit(() -> {
                    salida.await();
                    UUID c = repository.findOrCreate(quien, otro, UUID::randomUUID).id();
                    conversaciones.add(c);
                    repository.append(text(c, quien, "x"));
                    return null;
                }));
            }
            salida.countDown();
            for (Future<?> t : tareas) {
                t.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(conversaciones).hasSize(1);
        UUID c = conversaciones.iterator().next();
        Set<Long> numeros = new HashSet<>();
        repository.findLatest(c, 1000).forEach(m -> numeros.add(m.seq()));
        assertThat(numeros).hasSize(100);
    }

    private static TransferCompleted event(UUID recipient) {
        return new TransferCompleted(UUID.randomUUID(), ANA, UUID.randomUUID(), "Cuenta de ahorros •••• 4444",
                Money.of("50"), Money.ZERO, recipient, recipient == null ? null : UUID.randomUUID(), T0);
    }

    @Test
    void elOyenteLeEntregaAlCasoDeUsoQuienPagoCuantoYAQueCuenta() {
        RecordTransferMessageUseCase useCase = mock(RecordTransferMessageUseCase.class);

        new ChatTransferListener(useCase).on(event(LUIS));

        verify(useCase).execute(new RecordTransferMessageUseCase.Command(
                ANA, LUIS, Money.of("50"), "Cuenta de ahorros •••• 4444", T0));
    }

    @Test
    void siElChatFallaLaTransferenciaQueYaOcurrioNoSeRompe() {
        RecordTransferMessageUseCase useCase = mock(RecordTransferMessageUseCase.class);
        doThrow(new IllegalStateException("caído")).when(useCase).execute(any());

        new ChatTransferListener(useCase).on(event(LUIS)); // no lanza
        verify(useCase).execute(any());
    }
}
