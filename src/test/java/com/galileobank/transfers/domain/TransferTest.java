package com.galileobank.transfers.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferTest {

    private static final Instant NOW = Instant.parse("2026-12-06T15:00:00Z");

    private static Transfer transfer(String amount, String fee, String concept) {
        return new Transfer(UUID.randomUUID(), UUID.randomUUID(), TransferMode.OTROS, UUID.randomUUID(),
                "Banco Ejemplo 0012345", Money.of(amount), Money.of(fee), concept, "GB48210397", NOW);
    }

    @Test
    void elTotalEsMontoMasComision() {
        assertThat(transfer("100.00", "0.25", "alquiler").total()).isEqualTo(Money.of("100.25"));
    }

    @Test
    void elConceptoSeRecortaYUnoNuloQuedaVacio() {
        assertThat(transfer("1", "0", "  alquiler ").concept()).isEqualTo("alquiler");
        assertThat(transfer("1", "0", null).concept()).isEmpty();
    }

    @Test
    void rechazaMontoNoPositivoYComisionNegativa() {
        assertThatThrownBy(() -> transfer("0", "0", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> transfer("-5", "0", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> transfer("5", "-0.25", "x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaDatosObligatoriosNulos() {
        UUID id = UUID.randomUUID();
        Money uno = Money.of("1");
        assertThatThrownBy(() -> new Transfer(null, id, TransferMode.OTROS, id, "d", uno, uno, "", "GB1", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Transfer(id, id, null, id, "d", uno, uno, "", "GB1", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Transfer(id, id, TransferMode.OTROS, id, null, uno, uno, "", "GB1", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Transfer(id, id, TransferMode.OTROS, id, "d", uno, uno, "", null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Transfer(id, id, TransferMode.OTROS, id, "d", uno, uno, "", "GB1", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void soloElModoOtrosBancosCobraComisionYElModoSeLeeSinImportarMayusculas() {
        assertThat(TransferMode.PROPIAS.fee()).isEqualTo(Money.ZERO);
        assertThat(TransferMode.TERCEROS.fee()).isEqualTo(Money.ZERO);
        assertThat(TransferMode.OTROS.fee()).isEqualTo(Money.of("0.25"));
        assertThat(TransferMode.parse(" Terceros ")).isEqualTo(TransferMode.TERCEROS);
        assertThat(TransferMode.OTROS.code()).isEqualTo("otros");
        assertThatThrownBy(() -> TransferMode.parse("cualquiera")).isInstanceOf(IllegalArgumentException.class);
    }
}
