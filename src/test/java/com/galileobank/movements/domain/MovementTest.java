package com.galileobank.movements.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MovementTest {

    private static final Instant NOW = Instant.parse("2026-12-06T15:00:00Z");

    private static Movement movement(String title, String category, String amount) {
        return new Movement(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), title, category,
                Money.of(amount), NOW);
    }

    @Test
    void montoNegativoEsGastoYPositivoEsIngreso() {
        Movement gasto = movement("Compra en supermercado", "Débito", "-54.20");
        Movement ingreso = movement("Depósito de salario", "Ingreso", "1250");

        assertThat(gasto.isExpense()).isTrue();
        assertThat(gasto.isIncome()).isFalse();
        assertThat(ingreso.isIncome()).isTrue();
        assertThat(ingreso.isExpense()).isFalse();
    }

    @Test
    void recortaLosEspaciosDelTituloYLaCategoria() {
        Movement m = movement("  Pago de electricidad ", " Servicios  ", "-38.75");

        assertThat(m.title()).isEqualTo("Pago de electricidad");
        assertThat(m.category()).isEqualTo("Servicios");
    }

    @Test
    void rechazaTituloOCategoriaVacios() {
        assertThatThrownBy(() -> movement("  ", "Débito", "-1"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("título");
        assertThatThrownBy(() -> movement(null, "Débito", "-1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> movement("Compra", "", "-1"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("categoría");
        assertThatThrownBy(() -> movement("Compra", null, "-1")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaUnMovimientoDeMontoCero() {
        assertThatThrownBy(() -> movement("Compra", "Débito", "0.00"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cero");
    }

    @Test
    void rechazaDatosObligatoriosNulos() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> new Movement(null, id, id, "x", "y", Money.of("1"), NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Movement(id, null, id, "x", "y", Money.of("1"), NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Movement(id, id, null, "x", "y", Money.of("1"), NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Movement(id, id, id, "x", "y", null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Movement(id, id, id, "x", "y", Money.of("1"), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void elFiltroDecideQueMovimientosPasan() {
        Movement gasto = movement("Retiro en cajero", "Efectivo", "-80");
        Movement ingreso = movement("Transferencia recibida", "Ingreso", "45");

        assertThat(MovementFilter.TODOS.accepts(gasto)).isTrue();
        assertThat(MovementFilter.TODOS.accepts(ingreso)).isTrue();
        assertThat(MovementFilter.INGRESOS.accepts(ingreso)).isTrue();
        assertThat(MovementFilter.INGRESOS.accepts(gasto)).isFalse();
        assertThat(MovementFilter.GASTOS.accepts(gasto)).isTrue();
        assertThat(MovementFilter.GASTOS.accepts(ingreso)).isFalse();
    }
}
