package com.galileobank.shared.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Expone el reloj como dependencia inyectable en vez de llamar a {@code Instant.now()}
 * por todo el código. Así las reglas que dependen de la hora (vencimientos, fechas de
 * movimientos, expiración de códigos) se prueban con un reloj fijo y sin esperas.
 *
 * <p>Se usa UTC: la API guarda y devuelve instantes ISO-8601 en UTC y el front los
 * formatea a la zona del usuario.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
