package com.galileobank.transfers.web;

import com.galileobank.transfers.domain.TransferMode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Comisión de cada modo, para que la pantalla la muestre antes de confirmar (en lugar de calcularla en el front). */
@Schema(description = "Comisión por modo de transferencia.")
public record ComisionesResponse(
        @Schema(example = "0.00") BigDecimal propias,
        @Schema(example = "0.00") BigDecimal terceros,
        @Schema(example = "0.25") BigDecimal otros) {

    static ComisionesResponse current() {
        return new ComisionesResponse(
                TransferMode.PROPIAS.fee().amount(),
                TransferMode.TERCEROS.fee().amount(),
                TransferMode.OTROS.fee().amount());
    }
}
