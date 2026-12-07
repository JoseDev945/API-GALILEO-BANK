package com.galileobank.movements.domain;

/** Filtro de la pantalla de movimientos: todos, solo lo que entra o solo lo que sale. */
public enum MovementFilter {
    TODOS,
    INGRESOS,
    GASTOS;

    public boolean accepts(Movement movement) {
        return switch (this) {
            case TODOS -> true;
            case INGRESOS -> movement.isIncome();
            case GASTOS -> movement.isExpense();
        };
    }
}
