package com.galileobank.shared.secrets;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.core.env.Environment;

/**
 * Parámetros para conectarse a Infisical (propiedades {@code infisical.*}, es decir, variables de
 * entorno {@code INFISICAL_*}).
 *
 * <p>Se leen directamente del {@link Environment} y no con {@code @ConfigurationProperties}: esto
 * corre antes de que exista el contexto de Spring, que es justo cuando hay que traer los secretos.
 *
 * <p>La identidad de máquina usa <em>Universal Auth</em>: {@code clientId} + {@code clientSecret}.
 * Esas dos credenciales son lo único que se inyecta "a mano" en el contenedor; todo lo demás
 * (clave JWT, SMTP, SQL Server…) vive en Infisical.
 *
 * @param enabled      si es false la API no contacta a Infisical (desarrollo y pruebas)
 * @param url          base de la instancia (nube US/EU o autoalojada)
 * @param clientId     id de la identidad de máquina
 * @param clientSecret secreto de la identidad de máquina
 * @param projectId    id del proyecto de Infisical
 * @param environment  slug del ambiente dentro del proyecto ({@code dev}, {@code staging}, {@code prod})
 * @param secretPath   carpeta de la que se leen los secretos
 */
record InfisicalSettings(
        boolean enabled,
        String url,
        String clientId,
        String clientSecret,
        String projectId,
        String environment,
        String secretPath) {

    static final String URL_POR_DEFECTO = "https://us.infisical.com";

    /** Hosts donde se tolera HTTP: el tráfico no sale de la máquina (Infisical local de desarrollo). */
    private static final Set<String> HOSTS_LOCALES = Set.of("localhost", "127.0.0.1", "[::1]");

    static InfisicalSettings from(Environment env) {
        return new InfisicalSettings(
                env.getProperty("infisical.enabled", Boolean.class, false),
                quitarBarraFinal(env.getProperty("infisical.url", URL_POR_DEFECTO)),
                env.getProperty("infisical.client-id", ""),
                env.getProperty("infisical.client-secret", ""),
                env.getProperty("infisical.project-id", ""),
                env.getProperty("infisical.environment", ""),
                env.getProperty("infisical.secret-path", "/")); // INFISICAL_SECRET_PATH
    }

    /**
     * Falla con un mensaje que nombra las variables que faltan (nunca sus valores), para que un
     * despliegue mal configurado se detecte al arrancar y no con un 500 en plena operación.
     */
    void validate() {
        List<String> faltan = new ArrayList<>();
        if (clientId.isBlank()) {
            faltan.add("INFISICAL_CLIENT_ID");
        }
        if (clientSecret.isBlank()) {
            faltan.add("INFISICAL_CLIENT_SECRET");
        }
        if (projectId.isBlank()) {
            faltan.add("INFISICAL_PROJECT_ID");
        }
        if (environment.isBlank()) {
            faltan.add("INFISICAL_ENVIRONMENT");
        }
        if (!faltan.isEmpty()) {
            throw new IllegalStateException(
                    "Infisical está activado pero faltan variables de entorno: " + String.join(", ", faltan));
        }
        validarUrlSegura();
    }

    /** Los secretos y las credenciales viajan por esta conexión: solo se acepta HTTPS (o loopback). */
    private void validarUrlSegura() {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("INFISICAL_URL no es una URL válida");
        }
        boolean https = "https".equalsIgnoreCase(uri.getScheme());
        boolean httpLocal = "http".equalsIgnoreCase(uri.getScheme())
                && uri.getHost() != null
                && HOSTS_LOCALES.contains(uri.getHost().toLowerCase());
        if (!https && !httpLocal) {
            throw new IllegalStateException("INFISICAL_URL debe usar https (http solo en localhost)");
        }
    }

    private static String quitarBarraFinal(String valor) {
        return valor.endsWith("/") ? valor.substring(0, valor.length() - 1) : valor;
    }

    @Override
    public String toString() { // sin las credenciales, por si alguien registra el objeto en un log
        return "InfisicalSettings[enabled=" + enabled + ", url=" + url + ", projectId=" + projectId
                + ", environment=" + environment + ", secretPath=" + secretPath + "]";
    }
}
