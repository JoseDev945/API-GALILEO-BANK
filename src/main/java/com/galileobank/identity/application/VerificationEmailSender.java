package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import java.time.Duration;

/** Puerto de salida: entrega del código de verificación al correo del cliente. */
public interface VerificationEmailSender {

    /**
     * @param to       destinatario
     * @param code     código en claro (es la única vez que existe sin cifrar)
     * @param validFor tiempo que el cliente tiene para usarlo; se indica en el mensaje
     */
    void send(Email to, String code, Duration validFor);
}
