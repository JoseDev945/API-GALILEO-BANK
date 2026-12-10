package com.galileobank.payments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.payments.domain.PaymentCategory;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentsInfrastructureTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");

    private final InMemoryScheduledPaymentRepository repository = new InMemoryScheduledPaymentRepository();

    private static ScheduledPayment payment(UUID owner, String title, int day) {
        return new ScheduledPayment(UUID.randomUUID(), owner, "agua", title, "ref", Money.of("10"),
                LocalDate.of(2026, 12, day), Instant.parse("2026-12-06T15:00:00Z"));
    }

    @Test
    void devuelveSoloLosDelClienteOrdenadosPorVencimientoYAIgualFechaPorLlegada() {
        ScheduledPayment tarde = payment(ANA, "tarde", 20);
        ScheduledPayment igualA = payment(ANA, "igual A", 10);
        ScheduledPayment igualB = payment(ANA, "igual B", 10);
        ScheduledPayment temprano = payment(ANA, "temprano", 2);
        repository.save(tarde);
        repository.save(igualA);
        repository.save(igualB);
        repository.save(temprano);
        repository.save(payment(LUIS, "de otro", 1));
        repository.save(igualA); // guardar de nuevo no lo cambia de lugar

        assertThat(repository.findByOwner(ANA)).containsExactly(temprano, igualA, igualB, tarde);
        assertThat(repository.findByOwner(UUID.randomUUID())).isEmpty();
    }

    @Test
    void soloElDuenoPuedeQuitarloYQuitarloDosVecesDiceQueNoEstaba() {
        ScheduledPayment payment = payment(ANA, "x", 10);
        repository.save(payment);

        assertThat(repository.removeByIdAndOwner(payment.id(), LUIS)).isEmpty();
        assertThat(repository.findByOwner(ANA)).containsExactly(payment); // intacto
        assertThat(repository.removeByIdAndOwner(payment.id(), ANA)).contains(payment);
        assertThat(repository.removeByIdAndOwner(payment.id(), ANA)).isEmpty();
        assertThat(repository.findByOwner(ANA)).isEmpty();
        assertThat(repository.removeByIdAndOwner(UUID.randomUUID(), ANA)).isEmpty();
    }

    @Test
    void conMuchasPeticionesSimultaneasSoloUnaSeLlevaElPago() throws Exception {
        for (int vuelta = 0; vuelta < 100; vuelta++) {
            ScheduledPayment payment = payment(ANA, "x", 10);
            repository.save(payment);
            java.util.concurrent.CountDownLatch salida = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicInteger ganadoras = new java.util.concurrent.atomic.AtomicInteger();

            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(8)) {
                for (int i = 0; i < 8; i++) {
                    pool.submit(() -> {
                        salida.await();
                        if (repository.removeByIdAndOwner(payment.id(), ANA).isPresent()) {
                            ganadoras.incrementAndGet();
                        }
                        return null;
                    });
                }
                salida.countDown();
            }

            assertThat(ganadoras.get()).as("vuelta %d", vuelta).isEqualTo(1);
        }
    }

    @Test
    void elCatalogoTraeLasSeisCategoriasDelFrontYBuscaPorId() {
        StaticPaymentCategoryCatalog catalog = new StaticPaymentCategoryCatalog();

        assertThat(catalog.all()).extracting(PaymentCategory::name).containsExactly(
                "Electricidad", "Agua", "Internet y TV", "Telefonía", "Tarjetas", "Préstamos");
        assertThat(catalog.all()).extracting(PaymentCategory::icon)
                .containsExactly("bolt", "drop", "wifi", "phone", "card", "bank");
        assertThat(catalog.findById("internet-tv")).map(PaymentCategory::name).contains("Internet y TV");
        assertThat(catalog.findById("nada")).isEmpty();
        assertThat(catalog.findById(null)).isEmpty();
    }

    @Test
    void elHistorialDevuelveSoloLosPagosDelClienteElMasRecientePrimeroYRespetaElLimite() {
        InMemoryPaymentReceiptRepository repository = new InMemoryPaymentReceiptRepository();
        UUID ana = UUID.randomUUID();
        Instant t0 = Instant.parse("2026-12-06T15:00:00Z");
        var vieja = new com.galileobank.payments.domain.PaymentReceipt(UUID.randomUUID(), ana, "Agua", "A-1",
                com.galileobank.shared.domain.Money.of("10"), UUID.randomUUID(), t0);
        var empateA = new com.galileobank.payments.domain.PaymentReceipt(UUID.randomUUID(), ana, "Luz", "L-1",
                com.galileobank.shared.domain.Money.of("20"), UUID.randomUUID(), t0.plusSeconds(60));
        var empateB = new com.galileobank.payments.domain.PaymentReceipt(UUID.randomUUID(), ana, "Internet", "I-1",
                com.galileobank.shared.domain.Money.of("30"), UUID.randomUUID(), t0.plusSeconds(60)); // mismo instante
        var ajena = new com.galileobank.payments.domain.PaymentReceipt(UUID.randomUUID(), UUID.randomUUID(), "Gas", "G-1",
                com.galileobank.shared.domain.Money.of("40"), UUID.randomUUID(), t0.plusSeconds(120));
        repository.save(empateA);
        repository.save(vieja);
        repository.save(ajena);
        repository.save(empateB);

        assertThat(repository.findLatestByOwner(ana, 10)).containsExactly(empateB, empateA, vieja); // el empate: el último en llegar primero
        assertThat(repository.findLatestByOwner(ana, 2)).containsExactly(empateB, empateA);
        assertThat(repository.findLatestByOwner(UUID.randomUUID(), 10)).isEmpty();
    }
}
