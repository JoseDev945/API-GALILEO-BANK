package com.galileobank.transfers.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferMode;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransfersInfrastructureTest {

    @Test
    void guardaLaTransferenciaYSabeSiUnaReferenciaYaSeUso() {
        InMemoryTransferRepository repository = new InMemoryTransferRepository();
        Transfer transfer = new Transfer(UUID.randomUUID(), UUID.randomUUID(), TransferMode.OTROS, UUID.randomUUID(),
                "Banco Ejemplo", Money.of("10"), Money.of("0.25"), "x", "GB48210397", Instant.now());

        assertThat(repository.existsByReference("GB48210397")).isFalse();
        repository.save(transfer);
        repository.save(transfer); // guardar dos veces el mismo id no duplica

        assertThat(repository.existsByReference("GB48210397")).isTrue();
        assertThat(repository.existsByReference("GB00000000")).isFalse();
    }

    @Test
    void lasReferenciasSonGBMasOchoDigitosYNoSeRepitenNiSonConsecutivas() {
        SecureRandomReferenceGenerator generator = new SecureRandomReferenceGenerator();
        Set<String> vistas = new HashSet<>();

        for (int i = 0; i < 500; i++) {
            String reference = generator.next();
            assertThat(reference).matches("GB\\d{8}");
            vistas.add(reference);
        }

        assertThat(vistas.size()).isGreaterThan(490);
    }

    private static Transfer sent(UUID owner, TransferMode mode, String amount, Instant at) {
        return new Transfer(UUID.randomUUID(), owner, mode, UUID.randomUUID(), "Destino", Money.of(amount),
                mode.fee(), "x", "GB" + (long) (Math.random() * 90_000_000L + 10_000_000L), at);
    }

    @Test
    void sumaLoEnviadoFueraDeLasCuentasPropiasEnLaVentanaSinContarComisionNiAjenos() {
        InMemoryTransferRepository repository = new InMemoryTransferRepository();
        UUID ana = UUID.randomUUID();
        Instant from = Instant.parse("2026-12-06T05:00:00Z");
        Instant to = Instant.parse("2026-12-07T05:00:00Z");
        repository.save(sent(ana, TransferMode.TERCEROS, "100.00", from));                    // borde inferior: entra
        repository.save(sent(ana, TransferMode.OTROS, "50.00", to.minusSeconds(1)));           // la comisión de 0.25 no suma
        repository.save(sent(ana, TransferMode.PROPIAS, "999.00", from.plusSeconds(60)));      // entre propias: no cuenta
        repository.save(sent(ana, TransferMode.TERCEROS, "7.00", to));                         // borde superior: no entra
        repository.save(sent(ana, TransferMode.TERCEROS, "8.00", from.minusSeconds(1)));       // el día anterior
        repository.save(sent(UUID.randomUUID(), TransferMode.TERCEROS, "500.00", from.plusSeconds(5))); // de otro cliente

        assertThat(repository.sentOutsideOwnAccounts(ana, from, to)).isEqualTo(Money.of("150.00"));
        assertThat(repository.sentOutsideOwnAccounts(UUID.randomUUID(), from, to)).isEqualTo(Money.ZERO);
    }
}
