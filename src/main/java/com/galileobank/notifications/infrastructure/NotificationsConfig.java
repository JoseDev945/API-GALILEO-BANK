package com.galileobank.notifications.infrastructure;

import com.galileobank.notifications.application.ListNotificationsUseCase;
import com.galileobank.notifications.application.MarkAllNotificationsReadUseCase;
import com.galileobank.notifications.application.MarkNotificationReadUseCase;
import com.galileobank.notifications.application.NotificationPrefsRepository;
import com.galileobank.notifications.application.NotificationPrefsUseCases;
import com.galileobank.notifications.application.NotificationRepository;
import com.galileobank.notifications.application.NotifyMovementUseCase;
import com.galileobank.notifications.application.NotifyPaymentDueUseCase;
import com.galileobank.notifications.application.NotifySecurityUseCase;
import com.galileobank.shared.domain.IdGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de notificaciones: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class NotificationsConfig {

    @Bean
    NotifyMovementUseCase notifyMovementUseCase(
            NotificationRepository notifications, NotificationPrefsRepository prefs, IdGenerator ids) {
        return new NotifyMovementUseCase(notifications, prefs, ids);
    }

    @Bean
    NotifyPaymentDueUseCase notifyPaymentDueUseCase(
            NotificationRepository notifications, NotificationPrefsRepository prefs, IdGenerator ids) {
        return new NotifyPaymentDueUseCase(notifications, prefs, ids);
    }

    @Bean
    NotifySecurityUseCase notifySecurityUseCase(
            NotificationRepository notifications, NotificationPrefsRepository prefs, IdGenerator ids) {
        return new NotifySecurityUseCase(notifications, prefs, ids);
    }

    @Bean
    ListNotificationsUseCase listNotificationsUseCase(NotificationRepository notifications) {
        return new ListNotificationsUseCase(notifications);
    }

    @Bean
    MarkNotificationReadUseCase markNotificationReadUseCase(NotificationRepository notifications) {
        return new MarkNotificationReadUseCase(notifications);
    }

    @Bean
    MarkAllNotificationsReadUseCase markAllNotificationsReadUseCase(NotificationRepository notifications) {
        return new MarkAllNotificationsReadUseCase(notifications);
    }

    @Bean
    NotificationPrefsUseCases notificationPrefsUseCases(NotificationPrefsRepository prefs) {
        return new NotificationPrefsUseCases(prefs);
    }
}
