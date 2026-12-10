package com.galileobank.shared.secrets;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Infisical de mentira para las pruebas: levanta un servidor HTTP en loopback con los dos
 * endpoints que usa la API y registra lo que recibió. Evita depender de la red o de una cuenta real.
 */
final class FakeInfisicalServer implements AutoCloseable {

    final AtomicInteger llamadas = new AtomicInteger();
    final AtomicReference<String> cuerpoLogin = new AtomicReference<>();
    final AtomicReference<String> autorizacionSecretos = new AtomicReference<>();
    final AtomicReference<String> consultaSecretos = new AtomicReference<>();

    private final HttpServer server;
    /** Cuántas veces más debe contestar 503 al login (simula Infisical aún arrancando). */
    private final AtomicInteger loginNoDisponible = new AtomicInteger();
    private int estadoLogin = 200;
    private String respuestaLogin = "{\"accessToken\":\"token-abc\",\"expiresIn\":7200,"
            + "\"accessTokenMaxTTL\":7200,\"tokenType\":\"Bearer\"}";
    private int estadoSecretos = 200;
    private String respuestaSecretos = "{\"secrets\":["
            + "{\"secretKey\":\"JWT_SECRET\",\"secretValue\":\"valor-jwt\"},"
            + "{\"secretKey\":\"SPRING_MAIL_HOST\",\"secretValue\":\"smtp.ejemplo.com\"}],\"imports\":[]}";

    FakeInfisicalServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/v1/auth/universal-auth/login", exchange -> {
            llamadas.incrementAndGet();
            try (var entrada = exchange.getRequestBody()) {
                cuerpoLogin.set(new String(entrada.readAllBytes(), StandardCharsets.UTF_8));
            }
            if (loginNoDisponible.getAndDecrement() > 0) {
                responder(exchange, 503, "{}");
                return;
            }
            responder(exchange, estadoLogin, respuestaLogin);
        });
        server.createContext("/api/v4/secrets", exchange -> {
            llamadas.incrementAndGet();
            autorizacionSecretos.set(exchange.getRequestHeaders().getFirst("Authorization"));
            consultaSecretos.set(exchange.getRequestURI().getRawQuery());
            responder(exchange, estadoSecretos, respuestaSecretos);
        });
        server.start();
    }

    void loginResponde(int estado, String cuerpo) {
        this.estadoLogin = estado;
        this.respuestaLogin = cuerpo;
    }

    void loginNoDisponibleLasProximas(int veces) {
        loginNoDisponible.set(veces);
    }

    void secretosResponde(int estado, String cuerpo) {
        this.estadoSecretos = estado;
        this.respuestaSecretos = cuerpo;
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void responder(com.sun.net.httpserver.HttpExchange exchange, int estado, String cuerpo)
            throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
        exchange.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
