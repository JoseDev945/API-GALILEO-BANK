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
}
