package com.galileobank.accounts.infrastructure;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedad {@code galileo.dev.funds.initial-balance}: saldo de prueba que se deposita en la cuenta de ahorros de
 * cada cliente que se activa, <b>solo con persistencia en memoria</b> (desarrollo). Sin valor no se deposita nada;
 * con SQL Server (el perfil {@code prod} lo exige) el oyente ni se crea, para que nunca aparezca dinero de prueba
 * en producción. Variable de entorno: {@code GALILEO_DEV_FUNDS_INITIALBALANCE}.
 */
@ConfigurationProperties("galileo.dev.funds")
record DevFundsProperties(BigDecimal initialBalance) {

    boolean configured() {
        return initialBalance != null && initialBalance.signum() > 0;
    }
}
