package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.User;
import com.galileobank.shared.domain.ForbiddenException;
import com.galileobank.shared.domain.UnauthorizedException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoginUseCaseTest {

    private static final LoginCommand COMMAND = new LoginCommand("ana.morales", "Contraseña-123");
    private static final AccessToken TOKEN = new AccessToken("jwt", 3600);

    @Mock UserRepository users;
    @Mock SecretHasher hasher;
    @Mock TokenIssuer tokens;

    private LoginUseCase useCase;

    @BeforeEach
    void preparar() {
        when(hasher.hash("contraseña-señuelo-sin-uso")).thenReturn("hash-señuelo");
        useCase = new LoginUseCase(users, hasher, tokens);
    }

    private static User cuenta() {
        return User.register(UUID.randomUUID(), "ana.morales", "hash-clave", personal(), contact(), NOW);
    }

    @Test
    void conCredencialesCorrectasDeUnaCuentaActivaEmiteElToken() {
        User activa = cuenta().activate();
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(activa));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(true);
        when(tokens.issue(activa)).thenReturn(TOKEN);

        assertThat(useCase.execute(COMMAND)).isEqualTo(TOKEN);
    }

    @Test
    void unaClaveIncorrectaDaCredencialesInvalidasSinEmitirToken() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(cuenta().activate()));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code").isEqualTo("CREDENCIALES_INVALIDAS");
        verifyNoInteractions(tokens);
    }

    @Test
    void unUsuarioInexistenteDaElMismoErrorYGastaElMismoTrabajoDeHash() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.empty());
        when(hasher.matches("Contraseña-123", "hash-señuelo")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code").isEqualTo("CREDENCIALES_INVALIDAS");
        // Se comparó contra el hash señuelo: tarda lo mismo que con un usuario real.
        verify(hasher).matches("Contraseña-123", "hash-señuelo");
        verifyNoInteractions(tokens);
    }

    @Test
    void conLaClaveCorrectaPeroSinVerificarElCorreoRespondeProhibido() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(cuenta()));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(ForbiddenException.class)
                .extracting("code").isEqualTo("CUENTA_NO_VERIFICADA");
        verify(tokens, never()).issue(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void unaClaveIncorrectaEnUnaCuentaSinVerificarNoRevelaQueFaltaVerificar() {
        when(users.findByUsername("ana.morales")).thenReturn(Optional.of(cuenta()));
        when(hasher.matches("Contraseña-123", "hash-clave")).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void elComandoYElTokenNoExponenSecretosEnSuToString() {
        assertThat(COMMAND.toString()).doesNotContain("Contraseña-123");
        assertThat(TOKEN.toString()).doesNotContain("jwt");
    }
}
