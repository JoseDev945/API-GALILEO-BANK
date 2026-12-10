package com.galileobank.payments.infrastructure;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.payments.application.CancelScheduledPaymentUseCase;
import com.galileobank.payments.application.ListPaymentCategoriesUseCase;
import com.galileobank.payments.application.ListPaymentHistoryUseCase;
import com.galileobank.payments.application.ListUpcomingPaymentsUseCase;
import com.galileobank.payments.application.PayScheduledPaymentUseCase;
import com.galileobank.payments.application.PaymentCategoryCatalog;
import com.galileobank.payments.application.PaymentReceiptRepository;
import com.galileobank.payments.application.PaymentReminderLog;
import com.galileobank.payments.application.RemindDuePaymentsUseCase;
import com.galileobank.payments.application.SchedulePaymentUseCase;
import com.galileobank.payments.application.ScheduledPaymentRepository;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de pagos de servicios: catálogo y casos de uso (clases Java puras). */
@Configuration
@EnableConfigurationProperties(PaymentRemindersProperties.class)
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
            ScheduledPaymentRepository payments, AccountsApi accounts, PaymentReceiptRepository receipts,
            EventPublisher events, Clock clock) {
        return new PayScheduledPaymentUseCase(payments, accounts, receipts, events, clock);
    }

    @Bean
    ListPaymentHistoryUseCase listPaymentHistoryUseCase(PaymentReceiptRepository receipts) {
        return new ListPaymentHistoryUseCase(receipts);
    }

    @Bean
    RemindDuePaymentsUseCase remindDuePaymentsUseCase(
            ScheduledPaymentRepository payments, PaymentReminderLog log, EventPublisher events, Clock clock,
            PaymentRemindersProperties reminders) {
        return new RemindDuePaymentsUseCase(payments, log, events, clock, reminders.toPolicy());
    }

    @Bean
    CancelScheduledPaymentUseCase cancelScheduledPaymentUseCase(ScheduledPaymentRepository payments) {
        return new CancelScheduledPaymentUseCase(payments);
    }
}
