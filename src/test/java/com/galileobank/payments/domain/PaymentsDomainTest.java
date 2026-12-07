package com.galileobank.payments.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentsDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private static ScheduledPayment payment(String reference, String amount) {
        return new ScheduledPayment(UUID.randomUUID(), UUID.randomUUID(), "electricidad", "Electricidad", reference,
                Money.of(amount), LocalDate.of(2026, 12, 10), NOW);
    }

    @Test
    void laReferenciaSeRecortaYElPagoQuedaIgual() {
        ScheduledPayment payment = payment("  NIS-0045123 ", "38.75");

        assertThat(payment.reference()).isEqualTo("NIS-0045123");
        assertThat(payment.amount()).isEqualTo(Money.of("38.75"));
    }

    @Test
    void rechazaReferenciaVaciaOMuyLargaYMontoNoPositivo() {
        assertThatThrownBy(() -> payment("   ", "10")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payment("x".repeat(ScheduledPayment.MAX_REFERENCE_LENGTH + 1), "10"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(payment("x".repeat(ScheduledPayment.MAX_REFERENCE_LENGTH), "10").reference()).hasSize(40);
        assertThatThrownBy(() -> payment("ok", "0")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payment("ok", "-5")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaDatosNulos() {
        UUID id = UUID.randomUUID();
        Money amount = Money.of("1");
        LocalDate due = LocalDate.of(2026, 12, 10);
        assertThatThrownBy(() -> new ScheduledPayment(null, id, "a", "A", "r", amount, due, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, null, "a", "A", "r", amount, due, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, id, null, "A", "r", amount, due, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, id, "a", null, "r", amount, due, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, id, "a", "A", null, amount, due, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, id, "a", "A", "r", null, due, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, id, "a", "A", "r", amount, null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScheduledPayment(id, id, "a", "A", "r", amount, due, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PaymentCategory(null, "n", "i")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PaymentCategory("i", null, "i")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PaymentCategory("i", "n", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void losErroresTienenSuCodigoEstable() {
        assertThat(PaymentErrors.invalidCategory()).isInstanceOfSatisfying(BusinessRuleException.class,
                e -> assertThat(e.code()).isEqualTo("CATEGORIA_NO_VALIDA"));
        assertThat(PaymentErrors.invalidDueDate().code()).isEqualTo("FECHA_VENCIMIENTO_INVALIDA");
        assertThat(PaymentErrors.limitReached(50).code()).isEqualTo("LIMITE_PAGOS_PROGRAMADOS");
        assertThat(PaymentErrors.limitReached(50).getMessage()).contains("50");
        assertThat(PaymentErrors.notFound()).isInstanceOfSatisfying(NotFoundException.class,
                e -> assertThat(e.code()).isEqualTo("PAGO_NO_ENCONTRADO"));
    }
}
