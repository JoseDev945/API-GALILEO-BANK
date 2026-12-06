package com.galileobank.shared.secrets;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente mínimo de la API REST de Infisical: autentica con Universal Auth y lee los secretos de
 * un ambiente. Usa solo el cliente HTTP del JDK porque corre antes de que exista el contexto de
 * Spring (no hay beans ni {@code RestClient} todavía).
 *
 * <p>Regla de seguridad: ni los valores de los secretos ni el cuerpo de las respuestas de error
 * llegan a los mensajes de excepción ni a los logs.
 */
final class InfisicalClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final InfisicalSettings settings;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder().build();

    InfisicalClient(InfisicalSettings settings) {
        this.settings = settings;
        // HTTP/1.1 explícito: por defecto el JDK pide pasar a HTTP/2 con "Upgrade: h2c" en las URL
        // http:// y algunos Infisical autoalojados (Docker) contestan 405. Solo se hacen dos llamadas
        // al arrancar, así que HTTP/2 no aporta nada. En https no cambia nada importante.
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(TIMEOUT).build();
    }

    /**
     * @return secretos del ambiente: nombre → valor. Se devuelve como {@code Map<String, Object>}
     *         porque es lo que espera una fuente de propiedades de Spring.
     * @throws IllegalStateException si Infisical rechaza las credenciales o no responde
     */
    Map<String, Object> fetchSecrets() {
        String token = login();
        HttpRequest request = HttpRequest.newBuilder(secretsUri())
                .timeout(TIMEOUT)
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .GET()
                .build();
        JsonNode body = send(request, "leer los secretos");

        Map<String, Object> secrets = new LinkedHashMap<>();
        for (JsonNode secret : body.path("secrets")) {
            String name = secret.path("secretKey").asString("");
            if (!name.isBlank()) {
                secrets.put(name, secret.path("secretValue").asString(""));
            }
        }
        return secrets;
    }

    private String login() {
        String payload = json.writeValueAsString(Map.of(
                "clientId", settings.clientId(),
                "clientSecret", settings.clientSecret()));
        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url() + "/api/v1/auth/universal-auth/login"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
        String token = send(request, "autenticarse").path("accessToken").asString("");
        if (token.isBlank()) {
            throw new IllegalStateException("Infisical no devolvió un token de acceso");
        }
        return token;
    }

    /** Endpoint vigente (v4); el v3 {@code /secrets/raw} está marcado como obsoleto por Infisical. */
    private URI secretsUri() {
        return URI.create(settings.url() + "/api/v4/secrets"
                + "?projectId=" + encode(settings.projectId())
                + "&environment=" + encode(settings.environment())
                + "&secretPath=" + encode(settings.secretPath())
                + "&recursive=false"
                + "&includeImports=false"
                + "&expandSecretReferences=true");
    }

    private JsonNode send(HttpRequest request, String accion) {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                // Solo el código HTTP: el cuerpo podría traer datos que no queremos en los logs.
                throw new IllegalStateException(
                        "Infisical respondió HTTP " + response.statusCode() + " al " + accion);
            }
            return json.readTree(response.body());
        } catch (IOException e) {
            throw new IllegalStateException(
                    "No se pudo contactar a Infisical al " + accion + " (" + e.getClass().getSimpleName() + ")");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió la conexión con Infisical al " + accion);
        }
    }

    private static String encode(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
