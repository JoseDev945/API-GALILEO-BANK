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

    @ParameterizedTest
    @ValueSource(strings = {"a@.com", "a@b..com", "a@b.", "a@@b.com"})
    void rechazaDominiosConEtiquetasVacias(String invalido) {
        assertThatThrownBy(() -> new Email(invalido)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aceptaDominiosConVariosNiveles() {
        assertThat(new Email("ana@mail.correo.com.pa").value()).isEqualTo("ana@mail.correo.com.pa");
    }

    @Test
    void rechazaCorreosMasLargosQueElMaximoDelRfc() {
        String largo = "a".repeat(250) + "@b.com";

        assertThatThrownBy(() -> new Email(largo)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void laExpresionNoSufreBacktrackingExponencialNiPolinomial() {
        // Entrada hostil del hallazgo de CodeQL: "!@!." seguido de muchas repeticiones de "!.".
        // Se prueba el patrón directamente (sin el tope de largo) para garantizar que es lineal.
        String hostil = "!@!." + "!.".repeat(200_000);
        java.util.regex.Pattern patron = java.util.regex.Pattern.compile(Email.PATTERN);

        org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(
                java.time.Duration.ofSeconds(2), () -> patron.matcher(hostil).matches());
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
