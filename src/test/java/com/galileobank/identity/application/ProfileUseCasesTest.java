package com.galileobank.identity.application;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.User;
import com.galileobank.shared.domain.ConflictException;
import com.galileobank.shared.domain.NotFoundException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProfileUseCasesTest {

    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");

    @Mock UserRepository users;

    private final User ana = User.register(ID, "ana.morales", "hash", personal(), contact(), NOW).activate();

    /** El repositorio real aplica el cambio de forma atómica sobre lo guardado; aquí lo simulamos sobre `ana`. */
    @SuppressWarnings("unchecked")
    private void applyUpdates() {
        when(users.update(eq(ID), any())).thenAnswer(inv -> ((UnaryOperator<User>) inv.getArgument(1)).apply(ana));
    }

    @Test
    void devuelveElPerfilDelCliente() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));

        assertThat(new GetProfileUseCase(users).execute(ID)).isEqualTo(ana);
    }

    @Test
    void elNombreDeLaTarjetaEsNombresYApellidosEnMayusculas() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));

        assertThat(new GetHolderNameUseCase(users).holderNameOf(ID)).isEqualTo("ANA MORALES");
    }

    @Test
    void sinPerfilNoHayNombreParaLaTarjeta() {
        when(users.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new GetHolderNameUseCase(users).holderNameOf(ID))
                .isInstanceOf(NotFoundException.class)
                .extracting("code").isEqualTo("PERFIL_NO_ENCONTRADO");
    }

    @Test
    void sinPerfilResponde404() {
        when(users.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new GetProfileUseCase(users).execute(ID))
                .isInstanceOf(NotFoundException.class)
                .extracting("code").isEqualTo("PERFIL_NO_ENCONTRADO");
    }

    @Test
    void cambiaSoloLosCamposEnviadosYConservaElResto() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        applyUpdates();
        UpdateContactCommand command = new UpdateContactCommand(ID, null, null, "6999-0000", null);

        User result = new UpdateContactUseCase(users).execute(command);

        ContactData c = result.contact();
        assertThat(c.celular()).isEqualTo("6999-0000");
        assertThat(c.correo()).isEqualTo(contact().correo());
        assertThat(c.direccion()).isEqualTo(contact().direccion());
        assertThat(c.provincia()).isEqualTo(contact().provincia()); // provincia y distrito no se editan aquí
        verify(users).update(eq(ID), any());
        assertThat(result.passwordHash()).isEqualTo(ana.passwordHash()); // la contraseña no se toca
        assertThat(result.personal()).isEqualTo(ana.personal());
        assertThat(result.username()).isEqualTo(ana.username());
    }

    @Test
    void permiteCambiarElCorreoSiNadieMasLoUsa() {
        Email nuevo = new Email("ana.nueva@correo.com");
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        when(users.findByEmail(nuevo)).thenReturn(Optional.empty());
        applyUpdates();

        User result = new UpdateContactUseCase(users).execute(new UpdateContactCommand(ID, nuevo, "+1", null, "Otra calle"));

        assertThat(result.contact().correo()).isEqualTo(nuevo);
        assertThat(result.contact().codigoPais()).isEqualTo("+1");
        assertThat(result.contact().direccion()).isEqualTo("Otra calle");
    }

    @Test
    void rechazaUnCorreoQueYaPerteneceAOtraCuenta() {
        Email ocupado = new Email("otro@correo.com");
        User otra = User.register(UUID.randomUUID(), "otro.usuario", "hash", personal(),
                new ContactData(ocupado, "+507", "6000-0000", "Panamá", "Panamá", "X"), NOW);
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        when(users.findByEmail(ocupado)).thenReturn(Optional.of(otra));

        assertThatThrownBy(() -> new UpdateContactUseCase(users).execute(new UpdateContactCommand(ID, ocupado, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("CORREO_YA_REGISTRADO");
        verify(users, never()).update(any(), any());
    }

    @Test
    void repetirSuPropioCorreoNoEsUnConflicto() {
        when(users.findById(ID)).thenReturn(Optional.of(ana));
        applyUpdates();

        new UpdateContactUseCase(users).execute(new UpdateContactCommand(ID, contact().correo(), null, null, null));

        verify(users).update(eq(ID), any());
        verify(users, never()).findByEmail(any()); // ni siquiera hace falta consultar
    }

    @Test
    void sinPerfilNoPuedeActualizar() {
        when(users.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new UpdateContactUseCase(users).execute(new UpdateContactCommand(ID, null, null, "6000-0000", null)))
                .isInstanceOf(NotFoundException.class);
    }
}
