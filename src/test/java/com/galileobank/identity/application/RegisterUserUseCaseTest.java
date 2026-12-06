package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.command;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import com.galileobank.identity.domain.VerificationCode;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.ConflictException;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RegisterUserUseCaseTest {

    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final VerificationPolicy POLICY =
            new VerificationPolicy(Duration.ofMinutes(10), Duration.ofSeconds(60), 5);

    @Mock UserRepository users;
    @Mock VerificationCodeRepository codes;
    @Mock VerificationEmailSender emailSender;
    @Mock SecretHasher hasher;
    @Mock CodeGenerator codeGenerator;
    @Mock IdGenerator ids;

    private RegisterUserUseCase useCase;

    @BeforeEach
    void preparar() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        VerificationCodeIssuer issuer = new VerificationCodeIssuer(codes, emailSender, hasher, codeGenerator, clock, POLICY);
        useCase = new RegisterUserUseCase(users, hasher, ids, clock, issuer);
    }

    private void caminoFeliz() {
        when(ids.next()).thenReturn(ID);
        when(hasher.hash("Contraseña-123")).thenReturn("hash-clave");
        when(hasher.hash("004821")).thenReturn("hash-codigo");
        when(codeGenerator.next()).thenReturn("004821");
    }

    @Test
    void creaLaCuentaPendienteGuardandoSoloElHashDeLaClave() {
        caminoFeliz();

        useCase.execute(command());

        ArgumentCaptor<User> guardado = ArgumentCaptor.forClass(User.class);
        verify(users).add(guardado.capture());
        assertThat(guardado.getValue().status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(guardado.getValue().passwordHash()).isEqualTo("hash-clave");
        assertThat(guardado.getValue().id()).isEqualTo(ID);
        assertThat(guardado.getValue().username()).isEqualTo("ana.morales");
    }

    @Test
    void guardaElHashDelCodigoYEnviaElCodigoEnClaroPorCorreo() {
        caminoFeliz();

        useCase.execute(command());

        ArgumentCaptor<VerificationCode> codigo = ArgumentCaptor.forClass(VerificationCode.class);
        verify(codes).save(codigo.capture());
        assertThat(codigo.getValue().codeHash()).isEqualTo("hash-codigo");
        assertThat(codigo.getValue().expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
        // El correo lleva el código tal cual (es lo que lee el cliente); en la base solo queda el hash.
        verify(emailSender).send(contact().correo(), "004821", Duration.ofMinutes(10));
    }

    @Test
    void devuelveLoNecesarioParaLaPantallaDeConfirmacion() {
        caminoFeliz();

        CodeDispatch result = useCase.execute(command());

        assertThat(result.maskedEmail()).isEqualTo("ana•••@correo.com");
        assertThat(result.expiresInSeconds()).isEqualTo(600);
        assertThat(result.resendInSeconds()).isEqualTo(60);
    }

    @Test
    void rechazaUnUsuarioYaRegistradoSinGuardarNiEnviarNada() {
        when(users.existsByUsername("ana.morales")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(command()))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("USUARIO_YA_REGISTRADO");

        sinEfectos();
    }

    @Test
    void rechazaUnCorreoYaRegistrado() {
        when(users.existsByEmail(contact().correo())).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(command()))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("CORREO_YA_REGISTRADO");

        sinEfectos();
    }

    @Test
    void rechazaUnDocumentoYaRegistrado() {
        when(users.existsByDocument(TipoDocumento.CEDULA, "8-812-1904")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(command()))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("DOCUMENTO_YA_REGISTRADO");

        sinEfectos();
    }

    @Test
    void siOtraPeticionGanaLaCarreraDespuesDeLaComprobacionNoSeEmiteNingunCodigo() {
        // H-04: la comprobación previa pasó, pero al guardar (atómico) otro registro ya había tomado el dato.
        when(ids.next()).thenReturn(ID);
        when(hasher.hash("Contraseña-123")).thenReturn("hash-clave");
        org.mockito.Mockito.doThrow(IdentityErrors.emailTaken()).when(users).add(any());

        assertThatThrownBy(() -> useCase.execute(command()))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("CORREO_YA_REGISTRADO");

        // Sin cuenta guardada no hay código huérfano ni correo enviado.
        verifyNoInteractions(codes, emailSender);
    }

    @Test
    void rechazaAUnMenorDeEdadSinEnviarCodigo() {
        when(ids.next()).thenReturn(ID);
        when(hasher.hash(any())).thenReturn("hash");
        RegisterUserCommand menor = new RegisterUserCommand(
                "ana.morales", "Contraseña-123", personal(LocalDate.of(2015, 1, 1)), contact());

        assertThatThrownBy(() -> useCase.execute(menor))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("MENOR_DE_EDAD");

        verify(users, never()).add(any());
        verifyNoInteractions(emailSender, codes);
    }

    @Test
    void elComandoNoExponeLaClaveEnSuToString() {
        assertThat(command().toString()).doesNotContain("Contraseña-123");
    }

    /** Un rechazo por duplicado no debe dejar rastro: ni cuenta, ni código, ni correo. */
    private void sinEfectos() {
        verify(users, never()).add(any());
        verifyNoInteractions(codes, emailSender, hasher);
    }
}
