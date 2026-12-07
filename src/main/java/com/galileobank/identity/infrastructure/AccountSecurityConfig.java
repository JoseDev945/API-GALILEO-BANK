package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.ChangePasswordUseCase;
import com.galileobank.identity.application.GetSecurityUseCase;
import com.galileobank.identity.application.LoginAttemptLimiter;
import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.SecurityProfileRepository;
import com.galileobank.identity.application.SessionRepository;
import com.galileobank.identity.application.UpdateSecuritySettingsUseCase;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.shared.domain.EventPublisher;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea los casos de uso de la pantalla «Seguridad» (interruptores y cambio de contraseña). */
@Configuration
class AccountSecurityConfig {

    @Bean
    GetSecurityUseCase getSecurityUseCase(UserRepository users, SecurityProfileRepository profiles) {
        return new GetSecurityUseCase(users, profiles);
    }

    @Bean
    UpdateSecuritySettingsUseCase updateSecuritySettingsUseCase(SecurityProfileRepository profiles) {
        return new UpdateSecuritySettingsUseCase(profiles);
    }

    @Bean
    ChangePasswordUseCase changePasswordUseCase(
            UserRepository users, SecurityProfileRepository profiles, SessionRepository sessions, SecretHasher hasher,
            LoginAttemptLimiter limiter,
            EventPublisher events, Clock clock) {
        return new ChangePasswordUseCase(users, profiles, sessions, hasher, limiter, events, clock);
    }
}
