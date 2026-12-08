package com.galileobank.shared.startup;

import com.galileobank.shared.startup.ComprobacionDeArranque.Estado;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Imprime en la terminal, cuando la API ya arrancó, qué piezas quedaron bien y cuáles no.
 *
 * <p>Sirve para que quien levanta la API vea de un vistazo si de verdad está hablando con la base
 * de datos o si cayó en modo memoria, sin tener que adivinarlo por el comportamiento.
 *
 * <p>Reglas:
 * <ul>
 *   <li><b>Solo informa:</b> no detiene la aplicación. Cortar el arranque si falta la base es otra
 *       decisión (otra feature); aquí un fallo se ve, no se bloquea.</li>
 *   <li><b>Nunca revela secretos:</b> de la clave JWT solo se dice si existe; de la base, el motor y
 *       el nombre de la base, jamás la URL ni el usuario.</li>
 *   <li><b>La base se prueba de verdad</b> (abre una conexión y la valida), no solo se mira la
 *       configuración: una URL bien escrita no prueba que el servidor responda.</li>
 * </ul>
 */
@Component
public class ResumenDeArranque {

    private static final Logger log = LoggerFactory.getLogger(ResumenDeArranque.class);
    /** Segundos que se espera a que la base confirme que la conexión sirve. */
    private static final int ESPERA_BASE_SEGUNDOS = 3;
    private static final int MAX_DETALLE_ERROR = 160;

    private final Environment entorno;
    private final ObjectProvider<DataSource> baseDeDatos;
    /** Si la consola puede dibujar emojis; si no, se usan etiquetas de texto ([OK], [FALLO]...). */
    private final boolean emojis;

    public ResumenDeArranque(Environment entorno, ObjectProvider<DataSource> baseDeDatos) {
        this.entorno = entorno;
        this.baseDeDatos = baseDeDatos;
        this.emojis = aceptaEmojis(codificacionDeConsola());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        String puerto = entorno.getProperty("local.server.port", entorno.getProperty("server.port", "8080"));
        log.info("========== Galileo BANK API: resumen de arranque ==========");
        List<ComprobacionDeArranque> resultados = comprobar();
        List<String> lineas = lineas(resultados, puerto, emojis);
        for (int i = 0; i < lineas.size(); i++) {
            // Cada línea sale con el nivel de su estado, para que un fallo destaque en el log.
            if (i < resultados.size()) {
                registrar(resultados.get(i).estado(), lineas.get(i));
            } else {
                registrar(hayFallos(resultados) ? Estado.FALLO : Estado.OK, lineas.get(i));
            }
        }
    }

    /** Revisa cada pieza; ninguna comprobación lanza excepciones: un fallo es un resultado más. */
    public List<ComprobacionDeArranque> comprobar() {
        List<ComprobacionDeArranque> resultados = new ArrayList<>();
        resultados.add(persistencia());
        resultados.add(baseDeDatos());
        resultados.add(claveJwt());
        resultados.add(correo());
        resultados.add(secretos());
        resultados.add(observabilidad());
        return resultados;
    }

    /**
     * Una consola acepta emojis solo si su codificación puede escribirlos. La de Windows (Cp1252/Cp850) no:
     * los convertiría en '?' y ✅ y ❌ se verían iguales, que es justo lo que este resumen debe evitar.
     */
    static boolean aceptaEmojis(Charset consola) {
        var codificador = consola.newEncoder();
        return Arrays.stream(Estado.values()).allMatch(e -> codificador.canEncode(e.marca()));
    }

    /** Codificación con la que la JVM escribe en la terminal (Java 19+ la expone como stdout.encoding). */
    private static Charset codificacionDeConsola() {
        String nombre = System.getProperty("stdout.encoding");
        try {
            return nombre == null ? Charset.defaultCharset() : Charset.forName(nombre);
        } catch (RuntimeException e) {
            return StandardCharsets.US_ASCII; // desconocida: lo más seguro es no usar emojis
        }
    }

    static List<String> lineas(List<ComprobacionDeArranque> resultados, String puerto) {
        return lineas(resultados, puerto, true);
    }

    /** Arma las líneas de la terminal: una por pieza y una de cierre con los totales. */
    static List<String> lineas(List<ComprobacionDeArranque> resultados, String puerto, boolean emojis) {
        List<String> lineas = new ArrayList<>();
        for (ComprobacionDeArranque c : resultados) {
            lineas.add(marca(c.estado(), emojis) + " " + c.nombre() + ": " + c.detalle());
        }
        long ok = contar(resultados, Estado.OK);
        long avisos = contar(resultados, Estado.AVISO);
        long fallos = contar(resultados, Estado.FALLO);
        String separador = emojis ? " · " : " | ";
        String totales = ok + " " + simbolo(Estado.OK, emojis) + separador + avisos + " " + simbolo(Estado.AVISO, emojis)
                + separador + fallos + " " + simbolo(Estado.FALLO, emojis);
        lineas.add(hayFallos(resultados)
                ? "Arranque con fallos en el puerto " + puerto + " (" + totales + "): revisa las líneas marcadas."
                : "API lista en el puerto " + puerto + " (" + totales + ")");
        return lineas;
    }

    // --- Comprobaciones ----------------------------------------------------------------

    private ComprobacionDeArranque persistencia() {
        String modo = entorno.getProperty("galileo.persistence", "memory");
        boolean perfilSqlServer = Arrays.asList(entorno.getActiveProfiles()).contains("sqlserver");
        if (!"memory".equals(modo)) {
            return new ComprobacionDeArranque(Estado.OK, "Persistencia", "modo '" + modo + "'");
        }
        if (perfilSqlServer) {
            return new ComprobacionDeArranque(Estado.AVISO, "Persistencia",
                    "solo identidad usa SQL Server; el resto de módulos sigue en memoria y se pierde al reiniciar");
        }
        return new ComprobacionDeArranque(Estado.AVISO, "Persistencia",
                "todo en memoria: los datos se pierden al reiniciar");
    }

    private ComprobacionDeArranque baseDeDatos() {
        DataSource fuente = baseDeDatos.getIfAvailable();
        if (fuente == null) {
            boolean memoria = "memory".equals(entorno.getProperty("galileo.persistence", "memory"));
            return memoria
                    ? new ComprobacionDeArranque(Estado.AVISO, "Base de datos",
                            "sin conexión: la API corre en modo memoria (activa el perfil 'sqlserver' para usar la base)")
                    : new ComprobacionDeArranque(Estado.FALLO, "Base de datos",
                            "la persistencia exige una base real pero no hay conexión configurada");
        }
        long inicio = System.nanoTime();
        try (Connection conexion = fuente.getConnection()) {
            if (!conexion.isValid(ESPERA_BASE_SEGUNDOS)) {
                return new ComprobacionDeArranque(Estado.FALLO, "Base de datos",
                        "la conexión se abrió pero no pasó la validación");
            }
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            return new ComprobacionDeArranque(Estado.OK, "Base de datos",
                    "responde (" + conexion.getMetaData().getDatabaseProductName() + ", base '"
                            + conexion.getCatalog() + "', " + ms + " ms)");
        } catch (Exception e) {
            // Se captura todo: un fallo de la base se reporta, no debe tumbar el resumen.
            return new ComprobacionDeArranque(Estado.FALLO, "Base de datos", "no responde: " + resumir(e));
        }
    }

    private ComprobacionDeArranque claveJwt() {
        String secreto = entorno.getProperty("galileo.security.jwt.secret", "");
        return secreto.isBlank()
                ? new ComprobacionDeArranque(Estado.AVISO, "Clave JWT",
                        "sin clave configurada: se usa una aleatoria y los tokens mueren al reiniciar")
                : new ComprobacionDeArranque(Estado.OK, "Clave JWT", "configurada");
    }

    private ComprobacionDeArranque correo() {
        String modo = entorno.getProperty("galileo.mail.mode", "log");
        if (!"smtp".equals(modo)) {
            return new ComprobacionDeArranque(Estado.AVISO, "Correo",
                    "los códigos de verificación van al log (solo desarrollo)");
        }
        String host = entorno.getProperty("spring.mail.host", "");
        return host.isBlank()
                ? new ComprobacionDeArranque(Estado.FALLO, "Correo", "modo SMTP sin host (falta SPRING_MAIL_HOST)")
                : new ComprobacionDeArranque(Estado.OK, "Correo", "SMTP en " + host);
    }

    private ComprobacionDeArranque secretos() {
        return entorno.getProperty("infisical.enabled", Boolean.class, false)
                ? new ComprobacionDeArranque(Estado.OK, "Secretos", "cargados desde Infisical")
                : new ComprobacionDeArranque(Estado.OMITIDO, "Secretos", "Infisical apagado: solo variables de entorno");
    }

    private ComprobacionDeArranque observabilidad() {
        boolean hayDestino = !entorno.getProperty("OTEL_EXPORTER_OTLP_ENDPOINT", "").isBlank()
                || !entorno.getProperty("management.opentelemetry.tracing.export.otlp.endpoint", "").isBlank();
        return hayDestino
                ? new ComprobacionDeArranque(Estado.OK, "Observabilidad", "exporta por OTLP")
                : new ComprobacionDeArranque(Estado.OMITIDO, "Observabilidad",
                        "sin OTEL_EXPORTER_OTLP_ENDPOINT: intenta localhost:4318 y avisará de conexión (normal en local)");
    }

    // --- Utilidades --------------------------------------------------------------------

    /** Marca al inicio de cada línea: el emoji, o la etiqueta entre corchetes si la consola no los dibuja. */
    private static String marca(Estado estado, boolean emojis) {
        return emojis ? estado.marca() : "[" + estado.etiqueta() + "]";
    }

    /** Símbolo suelto para los totales: el emoji, o la etiqueta sin corchetes ("1 FALLO"). */
    private static String simbolo(Estado estado, boolean emojis) {
        return emojis ? estado.marca() : estado.etiqueta();
    }

    private static long contar(List<ComprobacionDeArranque> resultados, Estado estado) {
        return resultados.stream().filter(c -> c.estado() == estado).count();
    }

    private static boolean hayFallos(List<ComprobacionDeArranque> resultados) {
        return contar(resultados, Estado.FALLO) > 0;
    }

    private static void registrar(Estado estado, String linea) {
        switch (estado) {
            case FALLO -> log.error(linea);
            case AVISO -> log.warn(linea);
            default -> log.info(linea);
        }
    }

    /** Primera línea del mensaje, acotada: los errores de JDBC suelen traer varias líneas de rastro. */
    private static String resumir(Exception e) {
        String mensaje = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String primera = mensaje.lines().findFirst().orElse(mensaje).strip();
        return primera.length() > MAX_DETALLE_ERROR ? primera.substring(0, MAX_DETALLE_ERROR) + "..." : primera;
    }
}
