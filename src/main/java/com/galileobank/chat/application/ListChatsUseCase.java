package com.galileobank.chat.application;

import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import com.galileobank.identity.api.IdentityApi;
import com.galileobank.shared.domain.PersonName;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Caso de uso: la lista de chats del cliente, el de actividad más reciente primero. */
public class ListChatsUseCase {

    /** Lo que se muestra de un chat en la lista. */
    public record ChatView(
            UUID conversationId, UUID contactId, String contactName, String preview, Instant lastAt, long unread) {
    }

    static final String UNKNOWN_NAME = "Cliente Galileo";
    static final int PREVIEW_LENGTH = 60;

    private final ChatRepository chats;
    private final IdentityApi identity;

    public ListChatsUseCase(ChatRepository chats, IdentityApi identity) {
        this.chats = chats;
        this.identity = identity;
    }

    public List<ChatView> execute(UUID userId) {
        return chats.findByMember(userId).stream()
                .flatMap(c -> chats.findLast(c.id()).map(last -> view(userId, c, last)).stream())
                .sorted(Comparator.comparing(ChatView::lastAt).reversed())
                .toList();
    }

    private ChatView view(UUID userId, Conversation conversation, Message last) {
        UUID contactId = conversation.otherThan(userId);
        return new ChatView(conversation.id(), contactId, nameOf(contactId), preview(userId, last), last.sentAt(),
                chats.countUnread(conversation.id(), userId));
    }

    private String nameOf(UUID contactId) {
        try {
            return PersonName.titleCase(identity.holderNameOf(contactId));
        } catch (RuntimeException e) {
            return UNKNOWN_NAME; // un perfil que falta no debe tumbar toda la lista
        }
    }

    private static String preview(UUID userId, Message last) {
        if (last.kind() == Message.Kind.TRANSFER) {
            return (last.senderId().equals(userId) ? "Enviaste $" : "Te envió $") + format(last.amount().amount());
        }
        String text = last.text().replaceAll("\\s+", " ");
        return text.length() <= PREVIEW_LENGTH ? text : text.substring(0, PREVIEW_LENGTH - 1) + "…";
    }

    private static String format(BigDecimal amount) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(amount);
    }
}
