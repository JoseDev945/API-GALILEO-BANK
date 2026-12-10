package com.galileobank.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.shared.web.AvatarTone;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PersonNameTest {

    @Test
    void ponePrimeraLetraEnMayusculaDeCadaPalabraYAguantaEspaciosDeMas() {
        assertThat(PersonName.titleCase("ANA DE LA CRUZ")).isEqualTo("Ana De La Cruz");
        assertThat(PersonName.titleCase("  luis    pérez ")).isEqualTo("Luis Pérez");
        assertThat(PersonName.titleCase("MADONNA")).isEqualTo("Madonna");
    }

    @Test
    void lasInicialesSonLasDelPrimerNombreYElUltimoApellido() {
        assertThat(PersonName.initials("Ana De La Cruz")).isEqualTo("AC");
        assertThat(PersonName.initials("luis pérez")).isEqualTo("LP");
        assertThat(PersonName.initials("madonna")).isEqualTo("M");
    }

    @Test
    void elColorDelCirculoEsEstableYEsUnoDeLosCuatroDelFront() {
        UUID id = UUID.randomUUID();

        assertThat(AvatarTone.of(id)).isEqualTo(AvatarTone.of(id)).isIn(Set.of("blue", "gold", "green", "navy"));
        assertThat(AvatarTone.of(new UUID(0, Integer.MIN_VALUE))).isIn(Set.of("blue", "gold", "green", "navy")); // hash negativo
    }
}
