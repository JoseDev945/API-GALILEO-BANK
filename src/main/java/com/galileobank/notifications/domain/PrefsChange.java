package com.galileobank.notifications.domain;

/** Cambio parcial de preferencias: {@code null} = dejar como estaba. */
public record PrefsChange(
        Boolean push, Boolean email, Boolean sms, Boolean movements, Boolean payments, Boolean security,
        Boolean promotions) {
}
