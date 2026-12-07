package com.galileobank.cards.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.galileobank.cards.domain.Card;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/** Tarjeta del cliente. Nunca incluye el número completo, solo los últimos 4 dígitos. */
@Schema(description = "Tarjeta de débito o de crédito.")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TarjetaResponse(
        @Schema(description = "Id de la tarjeta") String id,
        @Schema(description = "debito o credito", example = "debito") String tipo,
        @Schema(description = "VISA o MASTERCARD", example = "VISA") String red,
        @Schema(description = "Últimos 4 dígitos del número", example = "4821") String ultimos4,
        @Schema(example = "ANA MORALES") String titular,
        @Schema(description = "Vencimiento MM/AA", example = "08/29") String vence,
        @Schema(description = "Solo crédito: línea total", example = "5000.00") BigDecimal limite,
        @Schema(description = "Solo crédito: crédito disponible", example = "2800.00") BigDecimal disponible,
        @Schema(description = "Bloqueada: no autoriza ninguna compra") boolean bloqueada,
        @Schema(description = "Autoriza compras por internet") boolean comprasEnLinea,
        @Schema(description = "Autoriza compras en el extranjero") boolean internacional) {

    private static final DateTimeFormatter EXPIRY = DateTimeFormatter.ofPattern("MM/yy");

    static TarjetaResponse from(Card card) {
        return new TarjetaResponse(
                card.id().toString(),
                card.type().code(),
                card.network().name(),
                card.last4(),
                card.holderName(),
                EXPIRY.format(card.expires()),
                card.creditLimit() == null ? null : card.creditLimit().amount(),
                card.available() == null ? null : card.available().amount(),
                card.blocked(),
                card.onlinePurchases(),
                card.international());
    }
}
