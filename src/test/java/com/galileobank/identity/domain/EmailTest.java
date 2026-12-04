package com.galileobank.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class EmailTest {

    @Test
    void normalizaEspaciosYMayusculas() {
        assertThat(new Email("  Ana.Morales@Correo.COM ").value()).isEqualTo("ana.morales@correo.com");
    }

    @Test
    void dosEscriturasDelMismoCorreoSonIguales() {
        assertThat(new Email("ANA@correo.com")).isEqualTo(new Email("ana@correo.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin-arroba", "a@b", "a b@correo.com", "@correo.com", "ana@", ""})
    void rechazaCorreosInvalidos(String invalido) {
        assertThatThrownBy(() -> new Email(invalido)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ofuscaMostrandoLosTresPrimerosCaracteres() {
        assertThat(new Email("ana.morales@correo.com").masked()).isEqualTo("ana•••@correo.com");
    }

    @Test
    void ofuscaCorreosConParteLocalCorta() {
        assertThat(new Email("jo@correo.com").masked()).isEqualTo("jo•••@correo.com");
    }
}
