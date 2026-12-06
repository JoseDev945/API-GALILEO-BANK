package com.galileobank.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Cantidad de dinero en dólares (USD), siempre con exactamente 2 decimales.
 *
 * <p><b>Por qué existe:</b> usar {@code double} para dinero produce errores de redondeo
 * (0.1 + 0.2 != 0.3). Este objeto de valor usa {@link BigDecimal}, es inmutable y
 * <i>rechaza</i> montos con más de 2 decimales en lugar de redondearlos en silencio:
 * en un banco, perder un centavo sin avisar es un error, no una conveniencia.
 *
 * <p>Puede ser negativo (el front muestra gastos como montos negativos), así que las
 * reglas de negocio de cada módulo deciden si un monto negativo es válido para ellas.
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

    private static final int SCALE = 2;

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "El monto no puede ser nulo");
        try {
            // UNNECESSARY lanza ArithmeticException si habría que redondear, es decir, si
            // llegan más de 2 decimales significativos (10.005 falla; 10.50 y 10.5 son válidos).
            amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("El monto no puede tener más de 2 decimales: " + amount, e);
        }
    }

    /** Crea un monto desde texto exacto, p. ej. {@code Money.of("54.20")}. */
    public static Money of(String value) {
        return new Money(new BigDecimal(value));
    }

    /** Crea un monto desde un {@link BigDecimal} (p. ej. el que llega en un DTO). */
    public static Money of(BigDecimal value) {
        return new Money(value);
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money negate() {
        return new Money(amount.negate());
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        return compareTo(other) >= 0;
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString();
    }
}
