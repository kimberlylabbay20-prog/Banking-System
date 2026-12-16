package com.kbank.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.kbank.ui.model.RegistrationRequest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the registration method through the real HTTP transport against a
 * local stub server. No real account, token or database is involved.
 */
class ApiClientRegistrationHttpTest {

    private static final String REGISTER_RESPONSE = """
            {"token":"stub-jwt","tokenType":"Bearer","expiresInMs":86400000}
            """;

    private HttpServer server;
    private ApiClient client;
    private final AtomicReference<RecordedRequest> lastRequest = new AtomicReference<>();
    private volatile StubResponse stub;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        client = new ApiClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void registerPostsExistingContractAndAcceptsCreated() throws Exception {
        stub(201, REGISTER_RESPONSE);
        RegistrationRequest request = request("Kimberly Labbay");

        assertNotNull(client.register(request).getToken());

        RecordedRequest sent = lastRequest();
        assertEquals("POST", sent.method());
        assertEquals("/api/auth/register", sent.path());
        assertTrue(sent.contentType().startsWith("application/json"));
        assertNull(sent.authorization(), "Registration must not send a bearer token");

        JsonNode body = Json.mapper().readTree(sent.body());
        assertEquals("Kimberly Labbay", body.get("username").asText());
        assertEquals("kimberly@example.com", body.get("email").asText());
        assertEquals("Kimberly", body.get("firstName").asText());
        assertEquals("Labbay", body.get("lastName").asText());
        assertTrue(body.get("password").isTextual());
    }

    @Test
    void registerRejectionPreservesSafeBackendMessage() {
        stub(409, "{\"message\":\"Username is already taken\"}");

        ApiException error = assertThrows(ApiException.class, () -> client.register(request("existing")));

        assertEquals(409, error.statusCode());
        assertEquals("Username is already taken", error.getMessage());
        assertEquals("/api/auth/register", lastRequest().path());
    }

    @Test
    void malformedCreatedResponseFailsSafely() {
        stub(201, "{\"token\":\"\"}");

        ApiException error = assertThrows(ApiException.class, () -> client.register(request("customer1")));

        assertEquals(201, error.statusCode());
        assertEquals("The server returned an invalid registration response.", error.getMessage());
    }

    private static RegistrationRequest request(String username) {
        return new RegistrationRequest(
                username, "kimberly@example.com", "Password1!",
                "Kimberly", null, "Labbay", null, null);
    }

    private void stub(int status, String body) {
        this.stub = new StubResponse(status, body);
    }

    private RecordedRequest lastRequest() {
        RecordedRequest request = lastRequest.get();
        assertNotNull(request, "No HTTP request was recorded");
        return request;
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        lastRequest.set(new RecordedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                body));

        StubResponse current = stub == null ? new StubResponse(201, REGISTER_RESPONSE) : stub;
        byte[] payload = current.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(current.status(), payload.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(payload);
        }
    }

    private record StubResponse(int status, String body) {
    }

    private record RecordedRequest(String method,
                                   String path,
                                   String authorization,
                                   String contentType,
                                   String body) {
    }
}
