package com.galileobank.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void normalizaSiempreADosDecimales() {
        assertThat(Money.of("10").amount()).isEqualByComparingTo("10.00");
        assertThat(Money.of("10").amount().scale()).isEqualTo(2);
        assertThat(Money.of("10.5").amount().scale()).isEqualTo(2);
    }

    @Test
    void montosIgualesSonIgualesSinImportarComoSeEscribieron() {
        // 10, 10.0 y 10.00 son el mismo dinero; si no, un record con BigDecimal los vería distintos.
        assertThat(Money.of("10")).isEqualTo(Money.of("10.00")).hasSameHashCodeAs(Money.of("10.0"));
    }

    @Test
    void rechazaMasDeDosDecimalesEnLugarDeRedondear() {
        assertThatThrownBy(() -> Money.of("10.005"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("más de 2 decimales");
    }

    @Test
    void aceptaCerosSobrantesAlFinal() {
        // 10.500 no pierde información al reducirlo a 2 decimales, así que es válido.
        assertThat(Money.of("10.500")).isEqualTo(Money.of("10.50"));
    }

    @Test
    void rechazaNulo() {
        assertThatThrownBy(() -> Money.of((BigDecimal) null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void sumaSinErroresDeRedondeoBinario() {
        // Con double, 0.1 + 0.2 da 0.30000000000000004.
        assertThat(Money.of("0.10").plus(Money.of("0.20"))).isEqualTo(Money.of("0.30"));
    }

    @Test
    void restaPuedeDarNegativo() {
        Money resultado = Money.of("54.20").minus(Money.of("100"));

        assertThat(resultado).isEqualTo(Money.of("-45.80"));
        assertThat(resultado.isNegative()).isTrue();
    }

    @Test
    void negaUnMonto() {
        assertThat(Money.of("38.75").negate()).isEqualTo(Money.of("-38.75"));
    }

    @Test
    void clasificaElSigno() {
        assertThat(Money.of("1").isPositive()).isTrue();
        assertThat(Money.of("-1").isNegative()).isTrue();
        assertThat(Money.ZERO.isZero()).isTrue();
        assertThat(Money.ZERO.isPositive()).isFalse();
        assertThat(Money.ZERO.isNegative()).isFalse();
    }

    @Test
    void comparaMontos() {
        assertThat(Money.of("3245.80")).isGreaterThan(Money.of("1120.45"));
        assertThat(Money.of("5").isGreaterThanOrEqualTo(Money.of("5.00"))).isTrue();
        assertThat(Money.of("4.99").isGreaterThanOrEqualTo(Money.of("5"))).isFalse();
    }

    @Test
    void toStringNoUsaNotacionCientifica() {
        assertThat(Money.of("1250").toString()).isEqualTo("1250.00");
    }
}
