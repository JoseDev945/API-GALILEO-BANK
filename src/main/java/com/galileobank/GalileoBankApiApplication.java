package com.galileobank;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada de la API de Galileo BANK.
 *
 * <p>La aplicación es un <b>monolito modular</b>: cada módulo de negocio (identidad,
 * cuentas, transferencias, tarjetas…) vive en su propio paquete bajo {@code com.galileobank}
 * y se comunica con los demás solo a través de su API pública. Así, cualquier módulo
 * puede extraerse a un microservicio más adelante sin reescribirlo.
 */
@SpringBootApplication
public class GalileoBankApiApplication {

    // El contexto de Spring vive tanto como el proceso y lo cierra su hook de apagado: no es una fuga.
    @SuppressWarnings("resource")
    public static void main(String[] args) {
        SpringApplication.run(GalileoBankApiApplication.class, args);
    }
}
