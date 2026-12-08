package com.galileobank.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.galileobank.identity.application.SecretHasher;
import com.galileobank.identity.application.UserRepository;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class DevUserSeederTest {

    private final UserRepository users = mock(UserRepository.class);

    private DevUserSeeder seeder(String usuario, String clave) {
        IdGenerator ids = UUID::randomUUID;
        SecretHasher hasher = mock(SecretHasher.class);
        return new DevUserSeeder(new DevUserProperties(usuario, clave), users, hasher, ids, Clock.systemUTC(),
                mock(EventPublisher.class));
    }

    @Test
    void sinCredencialesConfiguradasNoCreaNada() {
        seeder(null, null).run(new DefaultApplicationArguments());
        seeder("nova", " ").run(new DefaultApplicationArguments());

        verify(users, never()).add(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void conCredencialesCreaLaCuenta() {
        seeder("nova", "la-clave").run(new DefaultApplicationArguments());

        verify(users).add(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void laClaveNuncaApareceEnElToStringDeLasPropiedades() {
        assertThat(new DevUserProperties("nova", "secreta-123").toString()).doesNotContain("secreta-123");
    }
}
