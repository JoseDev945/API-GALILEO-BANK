package com.galileobank.shared.secrets;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * El cliente debe hablar HTTP/1.1.
 *
 * <p>El cliente del JDK, si no se le indica versión, intenta pasar a HTTP/2 y para eso manda la
 * cabecera {@code Upgrade: h2c} en las URL {@code http://}. Infisical v0.167 (autoalojado en
 * Docker, detrás de los puentes de puertos de Docker Desktop) contesta 405 a ese handshake, así
 * que la API no podía autenticarse y no arrancaba. Esta prueba reproduce ese servidor: rechaza con
 * 405 cualquier petición que pida el cambio de protocolo.
 */
class InfisicalClientHttp11Test {

    private static final String LOGIN = "{\"accessToken\":\"token-abc\",\"expiresIn\":7200,\"tokenType\":\"Bearer\"}";
    private static final String SECRETOS = "{\"secrets\":[{\"secretKey\":\"JWT_SECRET\",\"secretValue\":\"valor-jwt\"}]}";

    @Test
    void noPideCambioDeProtocoloANingunEndpoint() throws IOException {
        AtomicReference<String> upgradeLogin = new AtomicReference<>();
        AtomicReference<String> upgradeSecretos = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/v1/auth/universal-auth/login", ex -> responder(ex, upgradeLogin, LOGIN));
        server.createContext("/api/v4/secrets", ex -> responder(ex, upgradeSecretos, SECRETOS));
        server.start();
        try {
            InfisicalSettings settings = new InfisicalSettings(
                    true, "http://127.0.0.1:" + server.getAddress().getPort(),
                    "id-123", "super-secreto", "proyecto-1", "dev", "/");

            assertThat(new InfisicalClient(settings).fetchSecrets()).containsEntry("JWT_SECRET", "valor-jwt");
            assertThat(upgradeLogin.get()).as("Upgrade en el login").isNull();
            assertThat(upgradeSecretos.get()).as("Upgrade en la lectura de secretos").isNull();
        } finally {
            server.stop(0);
        }
    }

    /** 405 si la petición trae {@code Upgrade}; si no, la respuesta normal. */
    private static void responder(HttpExchange exchange, AtomicReference<String> upgrade, String cuerpoOk)
            throws IOException {
        try (var entrada = exchange.getRequestBody()) {
            entrada.readAllBytes();
        }
        upgrade.set(exchange.getRequestHeaders().getFirst("Upgrade"));
        int estado = upgrade.get() != null ? 405 : 200;
        byte[] bytes = (estado == 200 ? cuerpoOk : "{}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
        exchange.close();
    }
}
