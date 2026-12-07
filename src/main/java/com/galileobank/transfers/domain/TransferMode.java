package com.galileobank.transfers.domain;

import com.galileobank.shared.domain.Money;
import java.util.Locale;

/** Los tres modos de la pantalla Transferir. La comisión depende del modo. */
public enum TransferMode {
    /** Entre cuentas del mismo cliente. */
    PROPIAS("0.00"),
    /** A la cuenta de otro cliente de Galileo BANK. */
    TERCEROS("0.00"),
    /** A otro banco: el único con comisión. */
    OTROS("0.25");

    private final Money fee;

    TransferMode(String fee) {
        this.fee = Money.of(fee);
    }

    /** Lo que cobra el banco además del monto. Lo fija el servidor: el cliente no puede mandar su propia comisión. */
    public Money fee() {
        return fee;
    }

    /** Acepta el modo como lo usa el front ({@code propias}, {@code terceros}, {@code otros}), sin importar mayúsculas. */
    public static TransferMode parse(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
