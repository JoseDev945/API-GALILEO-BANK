package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.VerificationPolicy;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades {@code galileo.identity.verification.*}. Los valores por defecto aplican si no
 * se configura nada; se pueden ajustar por ambiente sin recompilar (p. ej. {@code 10m}, {@code 60s}).
 */
@ConfigurationProperties("galileo.identity.verification")
record VerificationProperties(
        @DefaultValue("10m") Duration codeTtl,
        @DefaultValue("60s") Duration resendCooldown,
        @DefaultValue("5") int maxAttempts) {

    VerificationPolicy toPolicy() {
        return new VerificationPolicy(codeTtl, resendCooldown, maxAttempts);
    }
}
