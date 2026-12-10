package com.galileobank.payments.infrastructure;

import com.galileobank.payments.application.RemindDuePaymentsUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Proceso periódico que dispara el recordatorio de pagos por vencer. Solo despierta al caso de uso: la regla vive
 * allí. Se apaga con {@code galileo.payments.reminders.enabled=false} (las pruebas lo apagan para no tener
 * avisos que lleguen solos).
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "galileo.payments.reminders.enabled", havingValue = "true", matchIfMissing = true)
class DuePaymentsReminderJob {

    private static final Logger LOG = LoggerFactory.getLogger(DuePaymentsReminderJob.class);

    private final RemindDuePaymentsUseCase remind;

    DuePaymentsReminderJob(RemindDuePaymentsUseCase remind) {
        this.remind = remind;
    }

    // fixedDelay: la siguiente corrida espera a que termine la anterior, nunca se pisan.
    @Scheduled(fixedDelayString = "${galileo.payments.reminders.interval:PT1H}",
            initialDelayString = "${galileo.payments.reminders.initial-delay:PT1M}")
    void run() {
        try {
            RemindDuePaymentsUseCase.Result result = remind.execute();
            if (result.reminded() > 0 || result.failed() > 0) {
                LOG.info("Recordatorio de pagos: {} avisados, {} fallidos (se reintentan)",
                        result.reminded(), result.failed());
            }
        } catch (RuntimeException e) {
            LOG.error("No se pudo correr el recordatorio de pagos; se reintenta en la próxima corrida", e);
        }
    }
}
