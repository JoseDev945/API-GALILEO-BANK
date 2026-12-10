package com.galileobank.chat.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import com.galileobank.identity.api.IdentityApi;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ChatUseCasesTest {

    private static final UUID ANA = new UUID(0, 1);
    private static final UUID LUIS = new UUID(0, 2);
    private static final UUID OTRO = new UUID(0, 3);
    private static final UUID CONVERSATION = new UUID(1, 1);
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");
    private static final Conversation CONV = Conversation.between(CONVERSATION, ANA, LUIS);

    private final AtomicLong counter = new AtomicLong(100);
    private final ChatRepository chats = mock(ChatRepository.class);
    private final IdentityApi identity = mock(IdentityApi.class);

    private UUID nextId() {
        return new UUID(9, counter.incrementAndGet());
    }

    // ---- tarjeta de transferencia -------------------------------------------------------------------------

    @Test
    void unaTransferenciaEntreClientesDejaLaTarjetaEnLaConversacionDeLaPareja() {
        var useCase = new RecordTransferMessageUseCase(chats, this::nextId);
        when(chats.findOrCreate(any(), any(), any())).thenReturn(CONV);

        useCase.execute(new RecordTransferMessageUseCase.Command(ANA, LUIS, Money.of("50"), "Cuenta •••• 4444", NOW));

        verify(chats).findOrCreate(org.mockito.ArgumentMatchers.eq(ANA), org.mockito.ArgumentMatchers.eq(LUIS), any());
        var saved = org.mockito.ArgumentCaptor.forClass(Message.class);
        verify(chats).append(saved.capture());
        assertThat(saved.getValue().kind()).isEqualTo(Message.Kind.TRANSFER);
        assertThat(saved.getValue().conversationId()).isEqualTo(CONVERSATION);
        assertThat(saved.getValue().senderId()).isEqualTo(ANA);
        assertThat(saved.getValue().amount()).isEqualTo(Money.of("50"));
        assertThat(saved.getValue().accountLabel()).isEqualTo("Cuenta •••• 4444");
        assertThat(saved.getValue().sentAt()).isEqualTo(NOW);
    }

    @Test
    void aOtroBancoOEntreCuentasPropiasNoHayChat() {
        var useCase = new RecordTransferMessageUseCase(chats, this::nextId);

        useCase.execute(new RecordTransferMessageUseCase.Command(ANA, null, Money.of("50"), "Otro banco", NOW));
        useCase.execute(new RecordTransferMessageUseCase.Command(ANA, ANA, Money.of("50"), "Cuenta •••• 1", NOW));

        verify(chats, never()).findOrCreate(any(), any(), any());
        verify(chats, never()).append(any());
    }

    // ---- enviar -----------------------------------------------------------------------------------------

    private final SendMessageUseCase send = new SendMessageUseCase(chats, this::nextId, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void unMiembroEscribeYElRemitenteEsElDelToken() {
        when(chats.findById(CONVERSATION)).thenReturn(Optional.of(CONV));
        when(chats.append(any())).thenAnswer(i -> ((Message) i.getArgument(0)).withSeq(4));

        Message sent = send.execute(LUIS, CONVERSATION, "  hola  ");

        assertThat(sent.text()).isEqualTo("hola");
        assertThat(sent.senderId()).isEqualTo(LUIS);
        assertThat(sent.seq()).isEqualTo(4);
        assertThat(sent.sentAt()).isEqualTo(NOW);
    }

    @Test
    void unAjenoOUnChatInexistenteDanElMismo404() {
        when(chats.findById(CONVERSATION)).thenReturn(Optional.of(CONV));
        when(chats.findById(new UUID(1, 2))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> send.execute(OTRO, CONVERSATION, "hola")).isInstanceOfSatisfying(NotFoundException.class,
                e -> assertThat(e.code()).isEqualTo("CHAT_NO_ENCONTRADO"));
        assertThatThrownBy(() -> send.execute(ANA, new UUID(1, 2), "hola")).isInstanceOf(NotFoundException.class);
        verify(chats, never()).append(any());
    }

    @Test
    void rechazaTextoVacioOMuyLargo() {
        when(chats.findById(CONVERSATION)).thenReturn(Optional.of(CONV));

        assertThatThrownBy(() -> send.execute(ANA, CONVERSATION, "   ")).isInstanceOfSatisfying(BusinessRuleException.class,
                e -> assertThat(e.code()).isEqualTo("MENSAJE_VACIO"));
        assertThatThrownBy(() -> send.execute(ANA, CONVERSATION, null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> send.execute(ANA, CONVERSATION, "x".repeat(1001))).isInstanceOfSatisfying(
                BusinessRuleException.class, e -> assertThat(e.code()).isEqualTo("MENSAJE_MUY_LARGO"));
        verify(chats, never()).append(any());
    }

    // ---- mensajes y visto -------------------------------------------------------------------------------

    @Test
    void sinDespuesDevuelveLosUltimosYConDespuesSoloLosNuevosConLimiteAcotado() {
        var list = new ListMessagesUseCase(chats);
        when(chats.findById(CONVERSATION)).thenReturn(Optional.of(CONV));

        list.execute(ANA, CONVERSATION, 0, 0);
        list.execute(ANA, CONVERSATION, 0, 5000);
        list.execute(ANA, CONVERSATION, 7, 10);

        verify(chats).findLatest(CONVERSATION, 50);
        verify(chats).findLatest(CONVERSATION, 100);
        verify(chats).findAfter(CONVERSATION, 7, 10);
        assertThatThrownBy(() -> list.execute(OTRO, CONVERSATION, 0, 10)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void marcarVistoLlegaHastaElUltimoMensajeYSoloParaMiembros() {
        var mark = new MarkChatReadUseCase(chats);
        when(chats.findById(CONVERSATION)).thenReturn(Optional.of(CONV));
        when(chats.findLast(CONVERSATION)).thenReturn(Optional.of(
                Message.text(nextId(), CONVERSATION, ANA, "hola", NOW).withSeq(6)));

        mark.execute(LUIS, CONVERSATION);

        verify(chats).markRead(CONVERSATION, LUIS, 6);
        assertThatThrownBy(() -> mark.execute(OTRO, CONVERSATION)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void marcarVistoUnChatSinMensajesNoHaceNada() {
        var mark = new MarkChatReadUseCase(chats);
        when(chats.findById(CONVERSATION)).thenReturn(Optional.of(CONV));
        when(chats.findLast(CONVERSATION)).thenReturn(Optional.empty());

        mark.execute(ANA, CONVERSATION);

        verify(chats, never()).markRead(any(), any(), org.mockito.ArgumentMatchers.anyLong());
    }

    // ---- lista de chats ---------------------------------------------------------------------------------

    @Test
    void laListaMuestraAlOtroConSuNombreLaVistaPreviaYLosNoLeidosConLaMasRecientePrimero() {
        var list = new ListChatsUseCase(chats, identity);
        UUID conv2 = new UUID(1, 2);
        Conversation withOtro = Conversation.between(conv2, ANA, OTRO);
        when(chats.findByMember(ANA)).thenReturn(List.of(CONV, withOtro));
        when(chats.findLast(CONVERSATION)).thenReturn(Optional.of(
                Message.transfer(nextId(), CONVERSATION, LUIS, Money.of("1250"), "Cuenta •••• 1", NOW).withSeq(1)));
        when(chats.findLast(conv2)).thenReturn(Optional.of(
                Message.text(nextId(), conv2, ANA, "Gracias por todo   lo de ayer " + "x".repeat(80), NOW.plusSeconds(60)).withSeq(2)));
        when(chats.countUnread(CONVERSATION, ANA)).thenReturn(1L);
        when(chats.countUnread(conv2, ANA)).thenReturn(0L);
        when(identity.holderNameOf(LUIS)).thenReturn("LUIS PÉREZ");
        when(identity.holderNameOf(OTRO)).thenThrow(new NotFoundException("PERFIL_NO_ENCONTRADO", "x"));

        var views = list.execute(ANA);

        assertThat(views).extracting(ListChatsUseCase.ChatView::conversationId).containsExactly(conv2, CONVERSATION);
        assertThat(views.get(0).contactName()).isEqualTo("Cliente Galileo"); // un perfil que falta no tumba la lista
        assertThat(views.get(0).preview()).hasSize(60).endsWith("…").startsWith("Gracias por todo lo de ayer");
        assertThat(views.get(1).contactName()).isEqualTo("Luis Pérez");
        assertThat(views.get(1).contactId()).isEqualTo(LUIS);
        assertThat(views.get(1).preview()).isEqualTo("Te envió $1,250.00");
        assertThat(views.get(1).unread()).isEqualTo(1);
    }

    @Test
    void lasTransferenciasQueHizoUnoDicenEnviasteYUnaConversacionSinMensajesNoSale() {
        var list = new ListChatsUseCase(chats, identity);
        UUID conv2 = new UUID(1, 2);
        when(chats.findByMember(ANA)).thenReturn(List.of(CONV, Conversation.between(conv2, ANA, OTRO)));
        when(chats.findLast(CONVERSATION)).thenReturn(Optional.of(
                Message.transfer(nextId(), CONVERSATION, ANA, Money.of("5"), "Cuenta •••• 1", NOW).withSeq(1)));
        when(chats.findLast(conv2)).thenReturn(Optional.empty());
        when(identity.holderNameOf(LUIS)).thenReturn("LUIS PÉREZ");

        var views = list.execute(ANA);

        assertThat(views).hasSize(1);
        assertThat(views.get(0).preview()).isEqualTo("Enviaste $5.00");
    }
}
