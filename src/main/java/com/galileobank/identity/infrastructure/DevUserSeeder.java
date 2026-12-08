package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.SeedDevUserUseCase;
import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Crea la cuenta de prueba al arrancar, solo si hay credenciales configuradas.
 *
 * <p>Solo se activa con persistencia {@code memory}: en memoria los datos se pierden en cada reinicio, así que
 * hay que volver a sembrarlos. Con una base de datos real (el perfil {@code prod} exige {@code sqlserver}) este
 * componente ni se crea, para que nunca aparezca una cuenta de prueba en producción.
 */
@Configuration
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
@EnableConfigurationProperties(DevUserProperties.class)
class DevUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    private final DevUserProperties properties;
    private final SeedDevUserUseCase seed;

    DevUserSeeder(
            DevUserProperties properties, UserRepository users, SecretHasher hasher, IdGenerator ids, Clock clock,
            EventPublisher events) {
        this.properties = properties;
        this.seed = new SeedDevUserUseCase(users, hasher, ids, clock, events);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.configured()) {
            return;
        }
        boolean created = seed.execute(properties.username(), properties.password());
        // Se registra el usuario, nunca la contraseña.
        log.info("Usuario de prueba '{}' {}", properties.username(), created ? "creado" : "ya existía");
    }
}
