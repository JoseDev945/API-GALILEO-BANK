package com.galileobank.movements.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.movements.domain.Movement;
import com.galileobank.movements.domain.MovementFilter;
import com.galileobank.movements.events.MovementRecorded;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MovementsUseCasesTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID ACCOUNT = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-000000000001");
    private static final UUID MOVEMENT_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-000000000099");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    private final MovementRepository repository = mock(MovementRepository.class);
    private final EventPublisher events = mock(EventPublisher.class);

    @Test
    void registrarGuardaElMovimientoConLaHoraDelServidor() {
        var useCase = new RecordMovementUseCase(repository, () -> MOVEMENT_ID, events, Clock.fixed(NOW, ZoneOffset.UTC));

        Movement result = useCase.execute(OWNER, ACCOUNT, "Compra en supermercado", "Débito", Money.of("-54.20"));

        ArgumentCaptor<Movement> saved = ArgumentCaptor.forClass(Movement.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue()).isEqualTo(result);
        assertThat(result.id()).isEqualTo(MOVEMENT_ID);
        assertThat(result.ownerId()).isEqualTo(OWNER);
        assertThat(result.accountId()).isEqualTo(ACCOUNT);
        assertThat(result.occurredAt()).isEqualTo(NOW);
        assertThat(result.amount()).isEqualTo(Money.of("-54.20"));
    }

    @Test
    void alAsentarloPublicaElEventoYSoloDespuesDeGuardar() {
        var useCase = new RecordMovementUseCase(repository, () -> MOVEMENT_ID, events, Clock.fixed(NOW, ZoneOffset.UTC));

        useCase.execute(OWNER, ACCOUNT, "Compra en supermercado", "Débito", Money.of("-54.20"));

        var orden = org.mockito.Mockito.inOrder(repository, events);
        orden.verify(repository).save(org.mockito.ArgumentMatchers.any(Movement.class));
        ArgumentCaptor<MovementRecorded> evento = ArgumentCaptor.forClass(MovementRecorded.class);
        orden.verify(events).publish(evento.capture());
        assertThat(evento.getValue().movementId()).isEqualTo(MOVEMENT_ID);
        assertThat(evento.getValue().ownerId()).isEqualTo(OWNER);
        assertThat(evento.getValue().accountId()).isEqualTo(ACCOUNT);
        assertThat(evento.getValue().title()).isEqualTo("Compra en supermercado");
        assertThat(evento.getValue().amount()).isEqualByComparingTo("-54.20");
        assertThat(evento.getValue().occurredAt()).isEqualTo(NOW);
    }

    @Test
    void listarAplicaElFiltroSobreLosMovimientosDelClienteYDeLaCuenta() {
        Movement gasto = new Movement(UUID.randomUUID(), OWNER, ACCOUNT, "Retiro", "Efectivo", Money.of("-80"), NOW);
        Movement ingreso = new Movement(UUID.randomUUID(), OWNER, ACCOUNT, "Salario", "Ingreso", Money.of("1250"), NOW);
        when(repository.findByOwner(OWNER, ACCOUNT)).thenReturn(List.of(ingreso, gasto));
        var useCase = new ListMovementsUseCase(repository);

        assertThat(useCase.execute(OWNER, ACCOUNT, MovementFilter.GASTOS)).containsExactly(gasto);
        assertThat(useCase.execute(OWNER, ACCOUNT, MovementFilter.INGRESOS)).containsExactly(ingreso);
        assertThat(useCase.execute(OWNER, ACCOUNT, MovementFilter.TODOS)).containsExactly(ingreso, gasto);
    }

    @Test
    void sinFiltroSeDevuelvenTodosYSinCuentaSeConsultanTodasLasDelCliente() {
        Movement gasto = new Movement(UUID.randomUUID(), OWNER, ACCOUNT, "Retiro", "Efectivo", Money.of("-80"), NOW);
        when(repository.findByOwner(OWNER, null)).thenReturn(List.of(gasto));

        assertThat(new ListMovementsUseCase(repository).execute(OWNER, null, null)).containsExactly(gasto);
    }
}
