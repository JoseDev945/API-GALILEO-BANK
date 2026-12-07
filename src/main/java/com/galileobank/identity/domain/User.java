package com.galileobank.identity.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Cuenta de acceso de un cliente.
 *
 * <p>Guarda únicamente el <b>hash</b> de la contraseña, nunca la contraseña. Es inmutable:
 * los cambios de estado devuelven una copia.
 */
public record User(
        UUID id,
        String username,
        String passwordHash,
        PersonalData personal,
        ContactData contact,
        UserStatus status,
        Instant createdAt) {

    /** Edad mínima para abrir una cuenta. */
    static final int MINIMUM_AGE = 18;

    /** La fecha de nacimiento se evalúa con el calendario de Panamá, no con el de UTC. */
    private static final ZoneId PANAMA = ZoneId.of("America/Panama");

    /**
     * Crea una cuenta nueva, siempre en estado pendiente de verificación.
     *
     * @throws com.galileobank.shared.domain.BusinessRuleException si el cliente es menor de edad
     */
    public static User register(
            UUID id, String username, String passwordHash, PersonalData personal, ContactData contact, Instant now) {
        LocalDate today = LocalDate.ofInstant(now, PANAMA);
        if (Period.between(personal.fechaNacimiento(), today).getYears() < MINIMUM_AGE) {
            throw IdentityErrors.underage();
        }
        return new User(id, username, passwordHash, personal, contact, UserStatus.PENDING_VERIFICATION, now);
    }

    /** Marca el correo como confirmado y deja la cuenta operativa. */
    public User activate() {
        return new User(id, username, passwordHash, personal, contact, UserStatus.ACTIVE, createdAt);
    }

    /** Copia con otro hash de contraseña (nunca la contraseña en claro); el resto de la cuenta no cambia. */
    public User withPasswordHash(String newPasswordHash) {
        return new User(id, username, newPasswordHash, personal, contact, status, createdAt);
    }

    /** Copia con otros datos de contacto; el resto de la cuenta no cambia. */
    public User withContact(ContactData newContact) {
        return new User(id, username, passwordHash, personal, newContact, status, createdAt);
    }

    @Override
    public String toString() {
        // Nunca se imprime el hash ni datos personales (esto puede terminar en un log).
        return "User[id=" + id + ", username=" + username + ", status=" + status + "]";
    }
}
