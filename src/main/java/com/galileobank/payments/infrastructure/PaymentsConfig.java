package com.galileobank.payments.infrastructure;

import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.payments.application.CancelScheduledPaymentUseCase;
import com.galileobank.payments.application.ListPaymentCategoriesUseCase;
import com.galileobank.payments.application.ListUpcomingPaymentsUseCase;
import com.galileobank.payments.application.PayScheduledPaymentUseCase;
import com.galileobank.payments.application.PaymentCategoryCatalog;
import com.galileobank.payments.application.SchedulePaymentUseCase;
import com.galileobank.payments.application.ScheduledPaymentRepository;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de pagos de servicios: catálogo y casos de uso (clases Java puras). */
@Configuration
class PaymentsConfig {

    @Bean
    PaymentCategoryCatalog paymentCategoryCatalog() {
        return new StaticPaymentCategoryCatalog();
    }

    @Bean
    ListPaymentCategoriesUseCase listPaymentCategoriesUseCase(PaymentCategoryCatalog catalog) {
        return new ListPaymentCategoriesUseCase(catalog);
    }

    @Bean
    ListUpcomingPaymentsUseCase listUpcomingPaymentsUseCase(ScheduledPaymentRepository payments) {
        return new ListUpcomingPaymentsUseCase(payments);
    }

    @Bean
    SchedulePaymentUseCase schedulePaymentUseCase(
            PaymentCategoryCatalog catalog, ScheduledPaymentRepository payments, IdGenerator ids, Clock clock) {
        return new SchedulePaymentUseCase(catalog, payments, ids, clock);
    }

    @Bean
    PayScheduledPaymentUseCase payScheduledPaymentUseCase(
            ScheduledPaymentRepository payments, MoveFundsUseCase moveFunds, RecordMovementUseCase recordMovement,
            Clock clock) {
        return new PayScheduledPaymentUseCase(payments, moveFunds, recordMovement, clock);
    }

    @Bean
    CancelScheduledPaymentUseCase cancelScheduledPaymentUseCase(ScheduledPaymentRepository payments) {
        return new CancelScheduledPaymentUseCase(payments);
    }
}
