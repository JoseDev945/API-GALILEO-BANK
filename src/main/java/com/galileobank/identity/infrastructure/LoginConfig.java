package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.LoginUseCase;
import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.TokenIssuer;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.shared.config.JwtProperties;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/** Cablea el inicio de sesión: caso de uso + emisor de tokens JWT. */
@Configuration
class LoginConfig {

    @Bean
    TokenIssuer tokenIssuer(JwtEncoder encoder, Clock clock, JwtProperties properties) {
        return new JwtTokenIssuer(encoder, clock, properties);
    }

    @Bean
    LoginUseCase loginUseCase(UserRepository users, SecretHasher hasher, TokenIssuer tokens) {
        return new LoginUseCase(users, hasher, tokens);
    }
}
