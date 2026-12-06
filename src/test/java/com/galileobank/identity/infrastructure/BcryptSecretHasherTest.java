package com.galileobank.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BcryptSecretHasherTest {

    private final BcryptSecretHasher hasher = new BcryptSecretHasher();

    @Test
    void elHashNoContieneElSecreto() {
        assertThat(hasher.hash("Contraseña-123")).doesNotContain("Contraseña-123").startsWith("$2");
    }

    @Test
    void elSecretoCorrectoCoincideYUnoIncorrectoNo() {
        String hash = hasher.hash("Contraseña-123");

        assertThat(hasher.matches("Contraseña-123", hash)).isTrue();
        assertThat(hasher.matches("contraseña-123", hash)).isFalse();
    }

    @Test
    void dosHashesDelMismoSecretoSonDistintosPorLaSalAleatoria() {
        assertThat(hasher.hash("123456")).isNotEqualTo(hasher.hash("123456"));
    }
}
