package com.galileobank.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SecureRandomCodeGeneratorTest {

    private final SecureRandomCodeGenerator generator = new SecureRandomCodeGenerator();

    @Test
    void siempreDevuelveSeisDigitos() {
        for (int i = 0; i < 2_000; i++) {
            assertThat(generator.next()).matches("\\d{6}");
        }
    }

    @Test
    void noRepiteElMismoCodigoSiempre() {
        Set<String> codigos = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            codigos.add(generator.next());
        }

        assertThat(codigos.size()).isGreaterThan(150);
    }
}
