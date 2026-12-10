package com.galileobank.payments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.payments.application.PaymentReminderPolicy;
import com.galileobank.payments.application.RemindDuePaymentsUseCase;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class PaymentRemindersInfrastructureTest {

    private static ScheduledPayment payment(int day) {
        return new ScheduledPayment(UUID.randomUUID(), UUID.randomUUID(), "agua", "Agua", "ref", Money.of("10"),
                LocalDate.of(2026, 12, day), Instant.parse("2026-12-01T15:00:00Z"));
    }

    @Test
    void elRegistroDejaAvisarUnaSolaVezYPermiteDevolverElAviso() {
        InMemoryPaymentReminderLog log = new InMemoryPaymentReminderLog();
        UUID id = UUID.randomUUID();

        assertThat(log.claim(id)).isTrue();
        assertThat(log.claim(id)).isFalse();
        log.release(id);
        assertThat(log.claim(id)).isTrue();
    }

    @Test
    void elRepositorioDevuelveLosQueVencenHastaElDiaInclusiveYLosVencidosPorFecha() {
        InMemoryScheduledPaymentRepository repository = new InMemoryScheduledPaymentRepository();
        ScheduledPayment vencido = payment(1);
        ScheduledPayment justo = payment(9);
        ScheduledPayment lejano = payment(10);
        repository.save(lejano);
        repository.save(justo);
        repository.save(vencido);

        assertThat(repository.findDueUntil(LocalDate.of(2026, 12, 9))).containsExactly(vencido, justo);
        assertThat(repository.findDueUntil(LocalDate.of(2026, 11, 30))).isEmpty();
    }

    @Test
    void laConfiguracionPorDefectoAvisaConTresDiasEnHoraDePanama() {
        PaymentRemindersProperties props = new Binder(new MapConfigurationPropertySource(Map.of()))
                .bindOrCreate("galileo.payments.reminders", PaymentRemindersProperties.class);

        assertThat(props.isEnabled()).isTrue();
        assertThat(props.toPolicy()).isEqualTo(new PaymentReminderPolicy(3, ZoneId.of("America/Panama")));
    }

    @Test
    void laConfiguracionSePuedeAjustarPorAmbiente() {
        PaymentRemindersProperties props = new Binder(new MapConfigurationPropertySource(Map.of(
                "galileo.payments.reminders.days-before", "7",
                "galileo.payments.reminders.zone", "UTC",
                "galileo.payments.reminders.enabled", "false")))
                .bindOrCreate("galileo.payments.reminders", PaymentRemindersProperties.class);

        assertThat(props.isEnabled()).isFalse();
        assertThat(props.toPolicy()).isEqualTo(new PaymentReminderPolicy(7, ZoneId.of("UTC")));
    }

    @Test
    void elProcesoPeriodicLlamaAlCasoDeUsoYUnFalloNoLoDetiene() {
        RemindDuePaymentsUseCase useCase = mock(RemindDuePaymentsUseCase.class);
        when(useCase.execute()).thenReturn(new RemindDuePaymentsUseCase.Result(2, 1));
        DuePaymentsReminderJob job = new DuePaymentsReminderJob(useCase);

        job.run();
        doThrow(new IllegalStateException("base caída")).when(useCase).execute();
        job.run(); // no propaga: la próxima corrida lo reintenta

        verify(useCase, org.mockito.Mockito.times(2)).execute();
    }
}
