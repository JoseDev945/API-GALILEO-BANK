package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.LoginAttemptLimiter;
import com.galileobank.identity.application.LoginUseCase;
import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.SessionRepository;
import com.galileobank.identity.application.TokenIssuer;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.shared.config.JwtProperties;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/** Cablea el inicio de sesión: caso de uso + emisor de tokens JWT + límite de intentos. */
@Configuration
@EnableConfigurationProperties(LoginProperties.class)
class LoginConfig {

    @Bean
    LoginAttemptLimiter loginAttemptLimiter(LoginProperties properties, Clock clock) {
        return new InMemoryLoginAttemptLimiter(properties.toPolicy(), clock);
    }

    @Bean
    TokenIssuer tokenIssuer(JwtEncoder encoder, Clock clock, JwtProperties properties) {
        return new JwtTokenIssuer(encoder, clock, properties);
    }

    @Bean
    LoginUseCase loginUseCase(
            UserRepository users, SecretHasher hasher, TokenIssuer tokens, LoginAttemptLimiter limiter,
            SessionRepository sessions, IdGenerator ids, Clock clock) {
        return new LoginUseCase(users, hasher, tokens, limiter, sessions, ids, clock);
    }
}
