package com.galileobank.identity.application;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;

/**
 * Caso de uso: editar correo, celular o dirección. Los datos personales (nombre, documento,
 * nacimiento...) no se pueden cambiar desde la app: se hace con soporte, como indica la ayuda.
 *
 * <p>El correo debe seguir siendo único. Cambiarlo no afecta el inicio de sesión (se entra con el
 * usuario), pero sí es el canal de recuperación; verificar el correo nuevo con un código antes de
 * aceptarlo queda como mejora pendiente.
 */
public class UpdateContactUseCase {

    private final UserRepository users;

    public UpdateContactUseCase(UserRepository users) {
        this.users = users;
    }

    public User execute(UpdateContactCommand command) {
        User user = users.findById(command.userId()).orElseThrow(IdentityErrors::profileNotFound);
        ContactData current = user.contact();

        if (command.correo() != null && !command.correo().equals(current.correo())) {
            boolean takenByAnother = users.findByEmail(command.correo())
                    .map(other -> !other.id().equals(user.id()))
                    .orElse(false);
            if (takenByAnother) {
                throw IdentityErrors.emailTaken();
            }
        }

        ContactData updated = new ContactData(
                command.correo() != null ? command.correo() : current.correo(),
                command.codigoPais() != null ? command.codigoPais() : current.codigoPais(),
                command.celular() != null ? command.celular() : current.celular(),
                current.provincia(),
                current.distrito(),
                command.direccion() != null ? command.direccion() : current.direccion());
        User saved = user.withContact(updated);
        users.save(saved);
        return saved;
    }
}
