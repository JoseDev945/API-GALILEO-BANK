package com.galileobank.payments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.payments.domain.PaymentCategory;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PaymentsUseCasesTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID PAYMENT_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000e1");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");
    // 6 de diciembre de 2026 en Panamá.
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);
    private static final PaymentCategory ELECTRICITY = new PaymentCategory("electricidad", "Electricidad", "bolt");

    private final PaymentCategoryCatalog catalog = mock(PaymentCategoryCatalog.class);
    private final ScheduledPaymentRepository payments = mock(ScheduledPaymentRepository.class);
    private final SchedulePaymentUseCase schedule = new SchedulePaymentUseCase(
            catalog, payments, () -> PAYMENT_ID, Clock.fixed(NOW, ZoneOffset.UTC));

    private SchedulePaymentUseCase.Command command(String categoryId, LocalDate due) {
        return new SchedulePaymentUseCase.Command(ANA, categoryId, "NIS-0045123", Money.of("38.75"), due);
    }

    private static ScheduledPayment existing() {
        return new ScheduledPayment(UUID.randomUUID(), ANA, "agua", "Agua", "r", Money.of("1"), TODAY, NOW);
    }

    @Test
    void programaElPagoConElNombreDeLaCategoriaYLaHoraDelServidor() {
        when(catalog.findById("electricidad")).thenReturn(Optional.of(ELECTRICITY));
        when(payments.findByOwner(ANA)).thenReturn(List.of());

        ScheduledPayment payment = schedule.execute(command("electricidad", TODAY.plusDays(4)));

        ArgumentCaptor<ScheduledPayment> saved = ArgumentCaptor.forClass(ScheduledPayment.class);
        verify(payments).save(saved.capture());
        assertThat(saved.getValue()).isEqualTo(payment);
        assertThat(payment.id()).isEqualTo(PAYMENT_ID);
        assertThat(payment.ownerId()).isEqualTo(ANA);
        assertThat(payment.title()).isEqualTo("Electricidad");
        assertThat(payment.categoryId()).isEqualTo("electricidad");
        assertThat(payment.amount()).isEqualTo(Money.of("38.75"));
        assertThat(payment.dueDate()).isEqualTo(TODAY.plusDays(4));
        assertThat(payment.createdAt()).isEqualTo(NOW);
    }

    @Test
    void unaCategoriaDesconocidaSeRechazaSinGuardarNada() {
        when(catalog.findById("zzz")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> schedule.execute(command("zzz", TODAY)))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("CATEGORIA_NO_VALIDA"));
        verify(payments, never()).save(any());
    }

    @Test
    void elVencimientoVaDesdeHoyHastaUnAnoEnFechaDePanama() {
        when(catalog.findById("electricidad")).thenReturn(Optional.of(ELECTRICITY));
        when(payments.findByOwner(ANA)).thenReturn(List.of());

        assertThat(schedule.execute(command("electricidad", TODAY)).dueDate()).isEqualTo(TODAY); // hoy vale
        assertThat(schedule.execute(command("electricidad", TODAY.plusDays(366))).dueDate())
                .isEqualTo(TODAY.plusDays(366));
        for (LocalDate invalid : List.of(TODAY.minusDays(1), TODAY.plusDays(367))) {
            assertThatThrownBy(() -> schedule.execute(command("electricidad", invalid)))
                    .isInstanceOfSatisfying(BusinessRuleException.class,
                            e -> assertThat(e.code()).isEqualTo("FECHA_VENCIMIENTO_INVALIDA"));
        }
    }

    @Test
    void aMedianocheDeUtcTodaviaEsAyerEnPanama() {
        // 2026-12-07T03:00Z = 6 de diciembre, 10 p. m. en Panamá: «hoy» sigue siendo el 6.
        SchedulePaymentUseCase lateNight = new SchedulePaymentUseCase(catalog, payments, () -> PAYMENT_ID,
                Clock.fixed(Instant.parse("2026-12-07T03:00:00Z"), ZoneOffset.UTC));
        when(catalog.findById("electricidad")).thenReturn(Optional.of(ELECTRICITY));
        when(payments.findByOwner(ANA)).thenReturn(List.of());

        assertThat(lateNight.execute(command("electricidad", TODAY)).dueDate()).isEqualTo(TODAY);
    }

    @Test
    void conElMaximoDePendientesNoSeAceptaOtro() {
        when(catalog.findById("electricidad")).thenReturn(Optional.of(ELECTRICITY));
        when(payments.findByOwner(ANA)).thenReturn(
                IntStream.range(0, SchedulePaymentUseCase.MAX_PENDING).mapToObj(i -> existing()).toList());

        assertThatThrownBy(() -> schedule.execute(command("electricidad", TODAY)))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("LIMITE_PAGOS_PROGRAMADOS"));
        verify(payments, never()).save(any());
    }

    @Test
    void listaLasCategoriasYLosPagosDelCliente() {
        when(catalog.all()).thenReturn(List.of(ELECTRICITY));
        ScheduledPayment payment = existing();
        when(payments.findByOwner(ANA)).thenReturn(List.of(payment));

        assertThat(new ListPaymentCategoriesUseCase(catalog).execute()).containsExactly(ELECTRICITY);
        assertThat(new ListUpcomingPaymentsUseCase(payments).execute(ANA)).containsExactly(payment);
    }

    @Test
    void cancelarUnoAjenoOInexistenteEs404() {
        UUID other = UUID.randomUUID();
        when(payments.removeByIdAndOwner(PAYMENT_ID, ANA)).thenReturn(Optional.of(existing()));
        when(payments.removeByIdAndOwner(PAYMENT_ID, other)).thenReturn(Optional.empty());
        CancelScheduledPaymentUseCase cancel = new CancelScheduledPaymentUseCase(payments);

        cancel.execute(ANA, PAYMENT_ID); // no lanza
        assertThatThrownBy(() -> cancel.execute(other, PAYMENT_ID))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.code()).isEqualTo("PAGO_NO_ENCONTRADO"));
    }

    @Test
    void elHistorialPideLosUltimosDelClienteConElLimiteAcotado() {
        PaymentReceiptRepository receipts = mock(PaymentReceiptRepository.class);
        ListPaymentHistoryUseCase history = new ListPaymentHistoryUseCase(receipts);
        var comprobante = new com.galileobank.payments.domain.PaymentReceipt(PAYMENT_ID, ANA, "Electricidad", "NIS-1",
                Money.of("38.75"), UUID.randomUUID(), NOW);
        when(receipts.findLatestByOwner(ANA, 20)).thenReturn(List.of(comprobante));

        assertThat(history.execute(ANA, 20)).containsExactly(comprobante);
        history.execute(ANA, 0);      // sin límite válido: el predeterminado
        history.execute(ANA, -3);
        history.execute(ANA, 100_000); // nunca más del máximo

        verify(receipts, org.mockito.Mockito.times(2)).findLatestByOwner(ANA, 50);
        verify(receipts).findLatestByOwner(ANA, 100);
    }
}
