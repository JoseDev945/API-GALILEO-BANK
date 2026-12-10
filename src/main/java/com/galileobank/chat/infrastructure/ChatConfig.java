package com.galileobank.chat.infrastructure;

import com.galileobank.chat.application.ChatRepository;
import com.galileobank.chat.application.ListChatsUseCase;
import com.galileobank.chat.application.ListMessagesUseCase;
import com.galileobank.chat.application.MarkChatReadUseCase;
import com.galileobank.chat.application.RecordTransferMessageUseCase;
import com.galileobank.chat.application.SendMessageUseCase;
import com.galileobank.identity.api.IdentityApi;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de chat: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class ChatConfig {

    @Bean
    RecordTransferMessageUseCase recordTransferMessageUseCase(ChatRepository chats, IdGenerator ids) {
        return new RecordTransferMessageUseCase(chats, ids);
    }

    @Bean
    SendMessageUseCase sendMessageUseCase(ChatRepository chats, IdGenerator ids, Clock clock) {
        return new SendMessageUseCase(chats, ids, clock);
    }

    @Bean
    ListChatsUseCase listChatsUseCase(ChatRepository chats, IdentityApi identity) {
        return new ListChatsUseCase(chats, identity);
    }

    @Bean
    ListMessagesUseCase listMessagesUseCase(ChatRepository chats) {
        return new ListMessagesUseCase(chats);
    }

    @Bean
    MarkChatReadUseCase markChatReadUseCase(ChatRepository chats) {
        return new MarkChatReadUseCase(chats);
    }
}
