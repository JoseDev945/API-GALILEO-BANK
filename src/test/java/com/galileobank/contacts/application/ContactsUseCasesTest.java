package com.galileobank.contacts.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.contacts.domain.FrequentContact;
import com.galileobank.identity.api.IdentityApi;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContactsUseCasesTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID LUIS = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private final ContactRepository contacts = mock(ContactRepository.class);
    private final IdentityApi identity = mock(IdentityApi.class);
    private final RecordFrequentContactUseCase record = new RecordFrequentContactUseCase(contacts, identity);
    private final ListFrequentContactsUseCase list = new ListFrequentContactsUseCase(contacts);

    @Test
    void anotaAlReceptorConSuNombreEnFormatoDeTitulo() {
        when(identity.holderNameOf(LUIS)).thenReturn("LUIS DE LA CRUZ");

        record.execute(new RecordFrequentContactUseCase.Command(ANA, LUIS, NOW));

        verify(contacts).recordSend(ANA, LUIS, "Luis De La Cruz", NOW);
    }

    @Test
    void sinReceptorEnGalileoOEntreCuentasPropiasNoAnotaNada() {
        record.execute(new RecordFrequentContactUseCase.Command(ANA, null, NOW));   // salió a otro banco
        record.execute(new RecordFrequentContactUseCase.Command(ANA, ANA, NOW));    // entre cuentas propias

        verify(contacts, never()).recordSend(any(), any(), any(), any());
    }

    @Test
    void listaConLimiteAcotado() {
        FrequentContact luis = FrequentContact.first(ANA, LUIS, "Luis Pérez", NOW);
        when(contacts.findTop(ANA, 5)).thenReturn(List.of(luis));
        when(contacts.findTop(any(), anyInt())).thenReturn(List.of());
        when(contacts.findTop(ANA, 5)).thenReturn(List.of(luis));

        assertThat(list.execute(ANA, 5)).containsExactly(luis);
        list.execute(ANA, 0);
        list.execute(ANA, 1000);

        verify(contacts).findTop(ANA, 8);   // sin límite válido: el predeterminado
        verify(contacts).findTop(ANA, 20);  // nunca más del máximo
    }
}
