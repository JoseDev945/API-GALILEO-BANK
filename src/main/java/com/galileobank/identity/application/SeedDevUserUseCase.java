package com.galileobank.identity.application;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.EstadoCivil;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.Sexo;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Caso de uso solo de <b>desarrollo</b>: deja lista una cuenta de prueba ya verificada para poder iniciar sesión
 * sin pasar por el registro y el código por correo.
 *
 * <ul>
 *   <li>Es idempotente: si el usuario ya existe no hace nada (así un reinicio no falla ni lo duplica).</li>
 *   <li>La cuenta nace <b>activa</b> y publica {@link UserActivated}, igual que al verificar el correo; así
 *       los módulos de cuentas y tarjetas le abren su cuenta de ahorros y su tarjeta de débito.</li>
 *   <li>La contraseña se guarda solo como hash, como en cualquier otra cuenta.</li>
 * </ul>
 */
public class SeedDevUserUseCase {

    private final UserRepository users;
    private final SecretHasher hasher;
    private final IdGenerator ids;
    private final Clock clock;
    private final EventPublisher events;

    public SeedDevUserUseCase(
            UserRepository users, SecretHasher hasher, IdGenerator ids, Clock clock, EventPublisher events) {
        this.users = users;
        this.hasher = hasher;
        this.ids = ids;
        this.clock = clock;
        this.events = events;
    }

    /** @return {@code true} si creó la cuenta; {@code false} si ya existía y no tocó nada */
    public boolean execute(String username, String password) {
        // El login pasa el usuario a minúsculas, así que la cuenta se guarda igual o nunca podría entrar.
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(normalized)) {
            return false;
        }
        User user = User.register(
                        ids.next(), normalized, hasher.hash(password), personal(normalized), contact(normalized), clock.instant())
                .activate();
        users.add(user);
        events.publish(new UserActivated(user.id(), clock.instant()));
        return true;
    }

    /** Datos ficticios; el documento lleva el usuario para que dos cuentas de prueba no choquen. */
    private static PersonalData personal(String username) {
        return new PersonalData("Nova", "Prueba", TipoDocumento.PASAPORTE, "DEV-" + username,
                LocalDate.of(1990, 1, 1), Sexo.FEMENINO, "Panameña", EstadoCivil.SOLTERO, "Cuenta de prueba");
    }

    /** El dominio {@code .example} está reservado: nunca llega un correo real a nadie. */
    private static ContactData contact(String username) {
        return new ContactData(new Email(username + "@galileobank.example"), "+507", "6000-0000",
                "Panamá", "Panamá", "Dirección de prueba");
    }
}
