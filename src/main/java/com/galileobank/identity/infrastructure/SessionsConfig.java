package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.ListDevicesUseCase;
import com.galileobank.identity.application.LogoutUseCase;
import com.galileobank.identity.application.RevokeDeviceUseCase;
import com.galileobank.identity.application.SessionChecker;
import com.galileobank.identity.application.SessionRepository;
import com.galileobank.shared.domain.ActiveSessionChecker;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea las sesiones: comprobación en cada petición, lista de dispositivos y cierre de sesión. */
@Configuration
class SessionsConfig {

    @Bean
    ActiveSessionChecker activeSessionChecker(SessionRepository sessions, Clock clock) {
        return new SessionChecker(sessions, clock);
    }

    @Bean
    ListDevicesUseCase listDevicesUseCase(SessionRepository sessions, Clock clock) {
        return new ListDevicesUseCase(sessions, clock);
    }

    @Bean
    RevokeDeviceUseCase revokeDeviceUseCase(SessionRepository sessions) {
        return new RevokeDeviceUseCase(sessions);
    }

    @Bean
    LogoutUseCase logoutUseCase(SessionRepository sessions) {
        return new LogoutUseCase(sessions);
    }
}
