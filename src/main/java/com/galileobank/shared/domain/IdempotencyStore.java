package com.galileobank.shared.domain;

/**
 * Puerto de salida de la idempotencia: recuerda qué respuesta se dio a cada «clave de idempotencia» para que un
 * reintento (doble toque, reenvío tras un corte de red) <b>no repita</b> una operación de dinero.
 *
 * <p>El adaptador en memoria sirve solo para desarrollo: con varias instancias o tras un reinicio la clave se
 * olvida. El de producción (SQL Server) debe guardar las claves en la base y reservar con una restricción única.
 */
public interface IdempotencyStore {

    /** Lo que se guarda de una operación ya terminada para poder repetir la misma respuesta. */
    record StoredResponse(int status, String contentType, String body) {
    }

    /** Resultado de reservar una clave. */
    sealed interface Begin {

        /** Primera vez: quien la recibe debe ejecutar la operación y luego {@code complete} o {@code release}. */
        record Started() implements Begin {
        }

        /** Otra petición con la misma clave aún se está procesando. */
        record InProgress() implements Begin {
        }

        /** La operación ya terminó con la misma solicitud: se devuelve la misma respuesta sin ejecutar nada. */
        record Replay(StoredResponse response) implements Begin {
        }

        /** La clave ya se usó con una solicitud distinta (otro monto, otro destino…): es un error del cliente. */
        record Mismatch() implements Begin {
        }
    }

    /**
     * Reserva la clave de forma <b>atómica</b>: dos peticiones simultáneas con la misma clave nunca reciben
     * {@code Started} las dos.
     *
     * @param scope       cliente + clave, para que nadie pueda adivinar ni reutilizar claves ajenas
     * @param fingerprint huella de la solicitud (método, ruta y cuerpo)
     */
    Begin begin(String scope, String fingerprint);

    /** La operación terminó bien: guarda su respuesta para repetirla en los reintentos. */
    void complete(String scope, StoredResponse response);

    /** La operación no se hizo (error): libera la clave para que el cliente pueda reintentar. */
    void release(String scope);
}
