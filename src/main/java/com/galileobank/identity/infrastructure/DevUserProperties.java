package com.galileobank.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades {@code galileo.dev.seed-user.*}: la cuenta de prueba que se crea al arrancar en desarrollo.
 *
 * <p>No tienen valor por defecto a propósito: sin ellas no se crea nada. Las credenciales viven en un archivo
 * local que no se versiona ({@code config/application.yml}) o en variables de entorno
 * ({@code GALILEO_DEV_SEEDUSER_USERNAME} / {@code GALILEO_DEV_SEEDUSER_PASSWORD}), nunca en el repositorio.
 */
@ConfigurationProperties("galileo.dev.seed-user")
record DevUserProperties(String username, String password) {

    boolean configured() {
        return username != null && !username.isBlank() && password != null && !password.isBlank();
    }

    @Override
    public String toString() {
        return "DevUserProperties[username=" + username + ", password=***]"; // la clave nunca va a un log
    }
}
