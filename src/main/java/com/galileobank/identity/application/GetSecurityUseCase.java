package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.SecuritySettings;
import com.galileobank.identity.domain.User;
import java.time.Instant;
import java.util.UUID;

/** Caso de uso: lo que muestra la pantalla «Seguridad» (interruptores y último cambio de clave). */
public class GetSecurityUseCase {

    /** @param passwordChangedAt último cambio de clave; si nunca cambió, la fecha en que se abrió la cuenta */
    public record View(SecuritySettings settings, Instant passwordChangedAt) {
    }

    private final UserRepository users;
    private final SecurityProfileRepository profiles;

    public GetSecurityUseCase(UserRepository users, SecurityProfileRepository profiles) {
        this.users = users;
        this.profiles = profiles;
    }

    public View execute(UUID userId) {
        User user = users.findById(userId).orElseThrow(IdentityErrors::profileNotFound);
        var profile = profiles.get(userId);
        return new View(profile.settings(),
                profile.passwordChangedAt() != null ? profile.passwordChangedAt() : user.createdAt());
    }
}
