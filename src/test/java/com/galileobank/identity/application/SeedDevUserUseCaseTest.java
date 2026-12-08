package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SeedDevUserUseCaseTest {

    private static final UUID ID = UUID.fromString("00000000-0000-7000-8000-000000000001");

    @Mock UserRepository users;
    @Mock SecretHasher hasher;
    @Mock IdGenerator ids;
    @Mock EventPublisher events;

    private SeedDevUserUseCase useCase;

    @BeforeEach
    void preparar() {
        useCase = new SeedDevUserUseCase(users, hasher, ids, Clock.fixed(NOW, ZoneOffset.UTC), events);
    }

    @Test
    void creaLaCuentaYaActivaConLaClaveSoloComoHash() {
        when(users.existsByUsername("nova")).thenReturn(false);
        when(ids.next()).thenReturn(ID);
        when(hasher.hash("la-clave")).thenReturn("hash-de-la-clave");

        boolean creada = useCase.execute("nova", "la-clave");

        assertThat(creada).isTrue();
        ArgumentCaptor<User> guardado = ArgumentCaptor.forClass(User.class);
        verify(users).add(guardado.capture());
        assertThat(guardado.getValue().username()).isEqualTo("nova");
        assertThat(guardado.getValue().passwordHash()).isEqualTo("hash-de-la-clave");
        assertThat(guardado.getValue().status()).isEqualTo(UserStatus.ACTIVE); // entra sin verificar correo
    }

    @Test
    void publicaUserActivatedParaQueSeLeAbranCuentaYTarjeta() {
        when(users.existsByUsername("nova")).thenReturn(false);
        when(ids.next()).thenReturn(ID);
        when(hasher.hash(any())).thenReturn("hash");

        useCase.execute("nova", "la-clave");

        ArgumentCaptor<UserActivated> evento = ArgumentCaptor.forClass(UserActivated.class);
        verify(events).publish(evento.capture());
        assertThat(evento.getValue().userId()).isEqualTo(ID);
        assertThat(evento.getValue().occurredAt()).isEqualTo(NOW);
    }

    @Test
    void normalizaElUsuarioAMinusculasComoHaceElLogin() {
        when(users.existsByUsername("nova")).thenReturn(false);
        when(ids.next()).thenReturn(ID);
        when(hasher.hash(any())).thenReturn("hash");

        useCase.execute("  Nova ", "la-clave");

        ArgumentCaptor<User> guardado = ArgumentCaptor.forClass(User.class);
        verify(users).add(guardado.capture());
        assertThat(guardado.getValue().username()).isEqualTo("nova");
    }

    @Test
    void siElUsuarioYaExisteNoHaceNadaNiPublicaEventos() {
        when(users.existsByUsername("nova")).thenReturn(true);

        boolean creada = useCase.execute("nova", "la-clave");

        assertThat(creada).isFalse();
        verify(users, never()).add(any());
        verifyNoInteractions(hasher, events);
    }
}
