package com.galileobank.identity.application;

import com.galileobank.identity.domain.SecurityChange;
import com.galileobank.identity.domain.SecuritySettings;
import java.util.UUID;

/** Caso de uso: encender o apagar interruptores de seguridad; solo cambia los que vienen informados. */
public class UpdateSecuritySettingsUseCase {

    private final SecurityProfileRepository profiles;

    public UpdateSecuritySettingsUseCase(SecurityProfileRepository profiles) {
        this.profiles = profiles;
    }

    public SecuritySettings execute(UUID userId, SecurityChange change) {
        return profiles.update(userId, profile -> profile.withSettings(change)).settings();
    }
}
