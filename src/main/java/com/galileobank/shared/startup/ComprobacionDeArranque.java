package com.galileobank.shared.startup;

/**
 * Resultado de revisar una pieza de la API al arrancar (base de datos, clave JWT, correo...).
 *
 * @param estado  qué tan bien quedó la pieza
 * @param nombre  etiqueta corta que se ve en la terminal
 * @param detalle una frase que explica el estado; nunca incluye secretos ni credenciales
 */
public record ComprobacionDeArranque(Estado estado, String nombre, String detalle) {

    /**
     * {@code AVISO} es "funciona, pero no es lo que irías a producción" (datos en memoria, correo al log);
     * {@code OMITIDO} es algo que no se usa a propósito (Infisical apagado) y no debe asustar.
     */
    public enum Estado {
        OK("✅"),
        AVISO("⚠️"),
        FALLO("❌"),
        OMITIDO("➖");

        private final String marca;

        Estado(String marca) {
            this.marca = marca;
        }

        public String marca() {
            return marca;
        }
    }
}
