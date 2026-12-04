package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.CodeGenerator;
import com.galileobank.identity.application.RegisterUserUseCase;
import com.galileobank.identity.application.ResendVerificationCodeUseCase;
import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.identity.application.VerificationCodeIssuer;
import com.galileobank.identity.application.VerificationCodeRepository;
import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.application.VerificationPolicy;
import com.galileobank.identity.application.VerifyEmailUseCase;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cablea los casos de uso con sus dependencias. Los casos de uso son clases Java puras (sin
 * anotaciones de Spring) para que la lógica de negocio no dependa del framework; es aquí,
 * en la capa externa, donde se registran como beans.
 */
@Configuration
@EnableConfigurationProperties(VerificationProperties.class)
class IdentityConfig {

    @Bean
    VerificationPolicy verificationPolicy(VerificationProperties properties) {
        return properties.toPolicy();
    }

    @Bean
    VerificationCodeIssuer verificationCodeIssuer(
            VerificationCodeRepository codes,
            VerificationEmailSender emailSender,
            SecretHasher hasher,
            CodeGenerator codeGenerator,
            Clock clock,
            VerificationPolicy policy) {
        return new VerificationCodeIssuer(codes, emailSender, hasher, codeGenerator, clock, policy);
    }

    @Bean
    RegisterUserUseCase registerUserUseCase(
            UserRepository users, SecretHasher hasher, IdGenerator ids, Clock clock, VerificationCodeIssuer issuer) {
        return new RegisterUserUseCase(users, hasher, ids, clock, issuer);
    }

    @Bean
    VerifyEmailUseCase verifyEmailUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            SecretHasher hasher,
            Clock clock,
            VerificationPolicy policy,
            EventPublisher events) {
        return new VerifyEmailUseCase(users, codes, hasher, clock, policy, events);
    }

    @Bean
    ResendVerificationCodeUseCase resendVerificationCodeUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            VerificationCodeIssuer issuer,
            Clock clock,
            VerificationPolicy policy) {
        return new ResendVerificationCodeUseCase(users, codes, issuer, clock, policy);
    }
}
