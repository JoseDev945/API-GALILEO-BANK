package com.galileobank.chat.domain;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.NotFoundException;

/** Catálogo de errores del módulo de chat. */
public final class ChatErrors {

    private ChatErrors() {
    }

    /** Mismo error si el chat no existe o es de otros: no revela qué conversaciones existen. */
    public static NotFoundException notFound() {
        return new NotFoundException("CHAT_NO_ENCONTRADO", "No encontramos ese chat.");
    }

    public static BusinessRuleException emptyMessage() {
        return new BusinessRuleException("MENSAJE_VACIO", "Escribe algo para enviar.");
    }

    public static BusinessRuleException messageTooLong(int max) {
        return new BusinessRuleException("MENSAJE_MUY_LARGO", "El mensaje no puede pasar de " + max + " caracteres.");
    }
}
