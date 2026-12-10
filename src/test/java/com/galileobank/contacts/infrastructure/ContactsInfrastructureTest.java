package com.galileobank.contacts.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.galileobank.contacts.application.RecordFrequentContactUseCase;
import com.galileobank.contacts.domain.FrequentContact;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.events.TransferCompleted;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ContactsInfrastructureTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-06T15:00:00Z");

    private final InMemoryContactRepository repository = new InMemoryContactRepository();

    @Test
    void ordenaPorMasEnviosYAIgualdadPorElMasReciente() {
        UUID luis = new UUID(0, 1);
        UUID eva = new UUID(0, 2);
        UUID tito = new UUID(0, 3);
        repository.recordSend(ANA, luis, "Luis", T0);
        repository.recordSend(ANA, eva, "Eva", T0.plusSeconds(10));
        repository.recordSend(ANA, tito, "Tito", T0.plusSeconds(20));
        repository.recordSend(ANA, luis, "Luis", T0.plusSeconds(30)); // Luis: 2 envíos

        List<FrequentContact> top = repository.findTop(ANA, 10);

        assertThat(top).extracting(FrequentContact::name).containsExactly("Luis", "Tito", "Eva");
        assertThat(top.get(0).sendCount()).isEqualTo(2);
        assertThat(repository.findTop(ANA, 2)).hasSize(2);
    }

    @Test
    void cadaClienteVeSoloLosSuyos() {
        UUID otro = UUID.randomUUID();
        repository.recordSend(ANA, UUID.randomUUID(), "Luis", T0);
        repository.recordSend(otro, UUID.randomUUID(), "Eva", T0);

        assertThat(repository.findTop(ANA, 10)).extracting(FrequentContact::name).containsExactly("Luis");
        assertThat(repository.findTop(UUID.randomUUID(), 10)).isEmpty();
    }

    @Test
    void dosEnviosSimultaneosAlMismoContactoNoPierdenLaCuenta() throws Exception {
        UUID luis = UUID.randomUUID();
        var pool = Executors.newFixedThreadPool(8);
        var salida = new CountDownLatch(1);
        try {
            var tareas = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 200; i++) {
                tareas.add(pool.submit(() -> {
                    salida.await();
                    repository.recordSend(ANA, luis, "Luis", T0);
                    return null;
                }));
            }
            salida.countDown();
            for (var t : tareas) {
                t.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(repository.findTop(ANA, 1).get(0).sendCount()).isEqualTo(200);
    }

    private static TransferCompleted event(UUID recipient) {
        return new TransferCompleted(UUID.randomUUID(), ANA, UUID.randomUUID(), "Cuenta •••• 1", Money.of("10"),
                Money.ZERO, recipient, recipient == null ? null : UUID.randomUUID(), T0);
    }

    @Test
    void elOyenteLeEntregaAlCasoDeUsoQuienPagoYQuienRecibio() {
        RecordFrequentContactUseCase useCase = mock(RecordFrequentContactUseCase.class);
        UUID luis = UUID.randomUUID();

        new FrequentContactsTransferListener(useCase).on(event(luis));

        verify(useCase).execute(new RecordFrequentContactUseCase.Command(ANA, luis, T0));
    }

    @Test
    void siLaLibretaFallaLaTransferenciaQueYaOcurrioNoSeRompe() {
        RecordFrequentContactUseCase useCase = mock(RecordFrequentContactUseCase.class);
        doThrow(new IllegalStateException("identidad caída")).when(useCase).execute(any());

        new FrequentContactsTransferListener(useCase).on(event(UUID.randomUUID())); // no lanza
        verify(useCase).execute(any());
    }
}
