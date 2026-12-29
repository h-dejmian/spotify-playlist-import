package org.example.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.sun.net.httpserver.HttpServer;
import org.example.models.SpotifyUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class SpotifyUserServiceTest {
    private SpotifyUserService spotifyUserService;
    private HttpServer server;
    private HttpClient httpClient;
    private String response;
    private String receivedRequestMethod;
    private String receivedRequestPath;
    private String receivedAuthorizationHeader;
    private int responseStatusCode;
    private static final int STATUS_CODE_CORRECT = 200;
    private static final int STATUS_CODE_UNAUTHORIZED = 401;

    @BeforeEach
    void setUp() throws IOException {
        responseStatusCode = STATUS_CODE_CORRECT;
        httpClient = HttpClient.newHttpClient();
        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        response = """
            {
                "id": "test-user-id",
                "display_name": "Test User"
            }
        """;

        server.createContext("/v1/me", exchange -> {
            receivedRequestMethod = exchange.getRequestMethod();
            receivedRequestPath = exchange.getRequestURI().getPath();
            receivedAuthorizationHeader = exchange.getRequestHeaders()
                    .getFirst("Authorization");

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatusCode, responseBytes.length);

            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(responseBytes);
            }
        });

        server.start();

        URI userEndpoint = URI.create(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/me"
        );

        spotifyUserService = new SpotifyUserService(httpClient, userEndpoint);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldReturnUserIfCorrectInput() {
        SpotifyUser result = spotifyUserService.getCurrentUser("test-access-token");

        assertEquals("GET", receivedRequestMethod);
        assertEquals("/v1/me", receivedRequestPath);
        assertEquals("Bearer test-access-token", receivedAuthorizationHeader);
        assertEquals("test-user-id", result.id());
        assertEquals("Test User", result.displayName());
    }

    @Test
    void shouldThrowExceptionIfResponseStatusIsNot200() {
        responseStatusCode = STATUS_CODE_UNAUTHORIZED;

        RuntimeException exception = assertThrows(RuntimeException.class, () -> spotifyUserService.getCurrentUser("test-access-token"));
        assertTrue(exception.getMessage().contains("401"));
    }

    @Test
    void shouldThrowExceptionIfConnectionFails() {
        server.stop(0);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> spotifyUserService.getCurrentUser("test-access-token"));
        assertTrue(exception.getMessage().contains("Nie udało się skomunikować ze Spotify."));
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    void shouldThrowExceptionIfResponseIsInvalidJson() {
        response = """
            {
                "id": "test
            }
        """;
        RuntimeException exception = assertThrows(RuntimeException.class, () -> spotifyUserService.getCurrentUser("test-access-token"));
        assertTrue(exception.getMessage().contains("Problem podczas przetwarzania JSON."));
        assertInstanceOf(JsonProcessingException.class, exception.getCause());
    }
}
