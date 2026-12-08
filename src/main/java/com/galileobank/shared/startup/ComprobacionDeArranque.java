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
        OK("✅", "OK"),
        AVISO("⚠️", "AVISO"),
        FALLO("❌", "FALLO"),
        OMITIDO("➖", "--");

        private final String emoji;
        private final String texto;

        Estado(String emoji, String texto) {
            this.emoji = emoji;
            this.texto = texto;
        }

        /** Marca con emoji, para consolas que los pueden dibujar (UTF-8). */
        public String marca() {
            return emoji;
        }

        /** Etiqueta en ASCII, para consolas que los convertirían en '?' (p. ej. Cp1252 en Windows). */
        public String etiqueta() {
            return texto;
        }
    }
}
