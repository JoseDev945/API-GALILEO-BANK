package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.CodeGenerator;
import com.galileobank.identity.application.RegisterUserUseCase;
import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.identity.application.VerificationCodeRepository;
import com.galileobank.identity.application.VerificationEmailSender;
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
    RegisterUserUseCase registerUserUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            VerificationEmailSender emailSender,
            SecretHasher hasher,
            CodeGenerator codeGenerator,
            IdGenerator ids,
            Clock clock,
            VerificationProperties properties) {
        return new RegisterUserUseCase(
                users, codes, emailSender, hasher, codeGenerator, ids, clock, properties.toPolicy());
    }
}
