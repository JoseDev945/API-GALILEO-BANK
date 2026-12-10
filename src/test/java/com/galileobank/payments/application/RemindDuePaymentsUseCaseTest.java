package com.galileobank.payments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.payments.events.PaymentDueSoon;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RemindDuePaymentsUseCaseTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    // 2026-12-07T02:30Z son las 21:30 del 6 de diciembre en Panamá (UTC-5): para el banco todavía es el día 6.
    private static final Instant NOW = Instant.parse("2026-12-07T02:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

    private final ScheduledPaymentRepository payments = mock(ScheduledPaymentRepository.class);
    private final PaymentReminderLog log = mock(PaymentReminderLog.class);
    private final EventPublisher events = mock(EventPublisher.class);
    private final RemindDuePaymentsUseCase useCase = new RemindDuePaymentsUseCase(payments, log, events,
            Clock.fixed(NOW, ZoneOffset.UTC), new PaymentReminderPolicy(3, ZoneId.of("America/Panama")));

    private static ScheduledPayment payment(String title, LocalDate due) {
        return new ScheduledPayment(UUID.randomUUID(), ANA, "agua", title, "ref-secreta", Money.of("38.75"), due,
                Instant.parse("2026-12-01T15:00:00Z"));
    }

    @Test
    void buscaLosQueVencenHastaLaVentanaContandoElDiaDelBancoNoElDelServidor() {
        useCase.execute();

        verify(payments).findDueUntil(TODAY.plusDays(3)); // el 9, no el 10 que daría el reloj en UTC
    }

    @Test
    void avisaUnaVezDeCadaPagoConLosDiasQueFaltanSinLaReferencia() {
        ScheduledPayment hoy = payment("Luz", TODAY);
        ScheduledPayment enTres = payment("Agua", TODAY.plusDays(3));
        ScheduledPayment vencido = payment("Gas", TODAY.minusDays(2));
        when(payments.findDueUntil(any())).thenReturn(List.of(vencido, hoy, enTres));
        when(log.claim(any())).thenReturn(true);

        assertThat(useCase.execute()).isEqualTo(new RemindDuePaymentsUseCase.Result(3, 0));

        ArgumentCaptor<PaymentDueSoon> sent = ArgumentCaptor.forClass(PaymentDueSoon.class);
        verify(events, org.mockito.Mockito.times(3)).publish(sent.capture());
        assertThat(sent.getAllValues()).extracting(PaymentDueSoon::daysUntilDue).containsExactly(-2, 0, 3);
        PaymentDueSoon first = sent.getAllValues().get(0);
        assertThat(first.paymentId()).isEqualTo(vencido.id());
        assertThat(first.ownerId()).isEqualTo(ANA);
        assertThat(first.title()).isEqualTo("Gas");
        assertThat(first.amount()).isEqualTo(Money.of("38.75"));
        assertThat(first.occurredAt()).isEqualTo(NOW);
        assertThat(first.toString()).doesNotContain("ref-secreta");
    }

    @Test
    void aUnPagoYaAvisadoNoSeLeVuelveAAvisar() {
        ScheduledPayment avisado = payment("Luz", TODAY);
        ScheduledPayment nuevo = payment("Agua", TODAY);
        when(payments.findDueUntil(any())).thenReturn(List.of(avisado, nuevo));
        when(log.claim(avisado.id())).thenReturn(false);
        when(log.claim(nuevo.id())).thenReturn(true);

        assertThat(useCase.execute()).isEqualTo(new RemindDuePaymentsUseCase.Result(1, 0));

        verify(events, org.mockito.Mockito.times(1)).publish(any());
    }

    @Test
    void siUnOyenteFallaSeLiberaElAvisoParaReintentarYSeSigueConLosDemas() {
        ScheduledPayment malo = payment("Luz", TODAY);
        ScheduledPayment bueno = payment("Agua", TODAY.plusDays(1));
        when(payments.findDueUntil(any())).thenReturn(List.of(malo, bueno));
        when(log.claim(any())).thenReturn(true);
        doThrow(new IllegalStateException("oyente caído")).when(events)
                .publish(org.mockito.ArgumentMatchers.argThat(e -> e instanceof PaymentDueSoon d && d.paymentId().equals(malo.id())));

        assertThat(useCase.execute()).isEqualTo(new RemindDuePaymentsUseCase.Result(1, 1));

        verify(log).release(malo.id());
        verify(log, never()).release(bueno.id());
    }

    @Test
    void sinPagosPorVencerNoHaceNada() {
        when(payments.findDueUntil(any())).thenReturn(List.of());

        assertThat(useCase.execute()).isEqualTo(new RemindDuePaymentsUseCase.Result(0, 0));
        verify(events, never()).publish(any());
    }
}
