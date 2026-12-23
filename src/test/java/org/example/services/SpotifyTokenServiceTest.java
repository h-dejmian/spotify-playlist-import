package org.example.services;

import com.sun.net.httpserver.HttpServer;
import org.example.AuthorizationResult;
import org.example.SpotifyTokenResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class SpotifyTokenServiceTest {
    private HttpServer server;
    private HttpClient httpClient;
    private String receivedRequestBody;
    private int responseStatusCode;
    private SpotifyTokenService tokenService;
    private AuthorizationResult authorizationResult;
    private String response;
    private static final int HTTP_RESPONSE_STATUS_OK = 200;
    private static final int STATUS_CODE_BAD_REQUEST = 400;

    @BeforeEach
    void setUp() throws IOException {
        responseStatusCode = HTTP_RESPONSE_STATUS_OK;
        httpClient = HttpClient.newHttpClient();
        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        response = """
            {
                "access_token": "test-access-token",
                "token_type": "Bearer",
                "scope": "playlist-modify-private",
                "expires_in": 3600,
                "refresh_token": "test-refresh-token"
            }
            """;

        server.createContext("/api/token", exchange -> {
            receivedRequestBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8
            );

        byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(responseStatusCode, responseBytes.length);

        try (var responseBody = exchange.getResponseBody()) {
            responseBody.write(responseBytes);
        }
        });

        server.start();

        tokenService = new SpotifyTokenService(
                httpClient,
                "test-client-id",
                "http://127.0.0.1:8080/callback",
                getTokenEndpoint()
        );

        authorizationResult = new AuthorizationResult(
                "test-authorization-code",
                "test-code-verifier"
        );

    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private URI getTokenEndpoint() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/token");
    }

    @Test
    void shouldExchangeAuthorizationCodeForToken() {
        SpotifyTokenResponse result = tokenService.exchangeCodeForToken(authorizationResult);

        assertEquals("test-access-token", result.accessToken());
        assertEquals("Bearer", result.tokenType());
        assertEquals("playlist-modify-private", result.scope());
        assertEquals(3600, result.expiresIn());
        assertEquals("test-refresh-token", result.refreshToken());

        assertNotNull(receivedRequestBody);

        Map<String, String> requestParams = Arrays.stream(receivedRequestBody.split("&"))
                .map(param -> param.split("=", 2))
                .collect(Collectors.toMap(
                        param -> URLDecoder.decode(param[0], StandardCharsets.UTF_8),
                        param -> URLDecoder.decode(param[1], StandardCharsets.UTF_8)
                ));

        assertEquals("test-client-id", requestParams.get("client_id"));
        assertEquals("authorization_code", requestParams.get("grant_type"));
        assertEquals("test-authorization-code", requestParams.get("code"));
        assertEquals("http://127.0.0.1:8080/callback", requestParams.get("redirect_uri"));
        assertEquals("test-code-verifier", requestParams.get("code_verifier"));
    }

    @Test
    void shouldThrowExceptionWhenSpotifyReturnsError() {
        responseStatusCode = STATUS_CODE_BAD_REQUEST;

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> tokenService.exchangeCodeForToken(authorizationResult)
        );

        assertTrue(exception.getMessage().contains("400"));
    }

    @Test
    void shouldThrowRuntimeExceptionWhenIOError() {
        server.stop(0);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> tokenService.exchangeCodeForToken(authorizationResult)
        );

        assertTrue(exception.getMessage().contains("Nie udało się skomunikować ze Spotify."));
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    void shouldThrowRuntimeExceptionWhenSpotifyReturnsInvalidJson() {
        response = "{ \"access_token\":";

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> tokenService.exchangeCodeForToken(authorizationResult)
        );

        assertTrue(exception.getMessage().contains("Nie udało się skomunikować ze Spotify."));
        assertInstanceOf(IOException.class, exception.getCause());
    }
}
