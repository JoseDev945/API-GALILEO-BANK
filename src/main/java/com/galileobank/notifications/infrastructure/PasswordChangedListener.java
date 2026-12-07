package com.galileobank.notifications.infrastructure;

import com.galileobank.identity.events.PasswordChanged;
import com.galileobank.notifications.application.NotifySecurityUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona al cambio de contraseña: avisa al cliente por si no fue él. Solo conoce el evento público de identidad. */
@Component
class PasswordChangedListener {

    private final NotifySecurityUseCase notifySecurity;

    PasswordChangedListener(NotifySecurityUseCase notifySecurity) {
        this.notifySecurity = notifySecurity;
    }

    @EventListener
    void on(PasswordChanged event) {
        notifySecurity.execute(new NotifySecurityUseCase.Command(event.userId(), "Contraseña actualizada",
                "Cambiaste la contraseña de tu cuenta. Si no fuiste tú, comunícate con soporte.", event.occurredAt()));
    }
}
