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
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SpotifyAuthenticationIntegrationTest {
    private SpotifyAuthService spotifyAuthService;
    private SpotifyTokenService spotifyTokenService;
    private CompletableFuture<URI> authorizationUriFuture;
    private ExecutorService executorService;
    private HttpClient httpClient;
    private HttpServer tokenServer;
    private static final int TEST_CALLBACK_PORT = 0;
    private static final int CALLBACK_TIMEOUT = 5;
    private static final int STATUS_CODE_CORRECT = 200;
    private String receivedRequestBody;
    private String response;
    private String receivedRequestMethod;
    private String receivedRequestPath;

    @BeforeEach
    void setUp() throws IOException {
        authorizationUriFuture = new CompletableFuture<>();

        httpClient = HttpClient.newHttpClient();
        tokenServer = HttpServer.create(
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

        tokenServer.createContext("/api/token", exchange -> {
            receivedRequestBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8
            );

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set("Content-Type", "application/json");
            receivedRequestMethod = exchange.getRequestMethod();
            receivedRequestPath = exchange.getRequestURI().getPath();

            exchange.sendResponseHeaders(200, responseBytes.length);
            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(responseBytes);
            }
        });

        tokenServer.start();

        spotifyAuthService = new SpotifyAuthService("test-client-id", TEST_CALLBACK_PORT, authorizationUriFuture::complete);
        executorService = Executors.newSingleThreadExecutor();
    }

    @AfterEach
    void tearDown() {
        if (tokenServer != null) {
            tokenServer.stop(0);
        }
        executorService.shutdownNow();
    }

    @Test
    void shouldAuthorizeAndRetrieveAccessToken() {
        Future<AuthorizationResult> resultFuture = executorService.submit(spotifyAuthService::authorize);
        try {
            URI authorizationUri = authorizationUriFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);

            Map<String, String> queryParams = parseQueryParams(authorizationUri.getRawQuery());
            String redirectUri = queryParams.get("redirect_uri");

            spotifyTokenService = new SpotifyTokenService(
                    httpClient,
                    "test-client-id",
                    redirectUri,
                    getTokenEndpoint()
            );

            String callbackUrl = queryParams.get("redirect_uri") + "?code=test-authorization-code&state=" + queryParams.get("state");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(callbackUrl))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(STATUS_CODE_CORRECT, response.statusCode());

            AuthorizationResult authorizationResult = resultFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);

            SpotifyTokenResponse result = spotifyTokenService.exchangeCodeForToken(authorizationResult);

            assertEquals("POST", receivedRequestMethod);
            assertEquals("/api/token", receivedRequestPath);

            assertEquals("test-access-token", result.accessToken());
            assertEquals("Bearer", result.tokenType());
            assertEquals("playlist-modify-private", result.scope());
            assertEquals(3600, result.expiresIn());
            assertEquals("test-refresh-token", result.refreshToken());

            Map<String, String> requestParams = parseQueryParams(receivedRequestBody);

            assertEquals("test-client-id", requestParams.get("client_id"));
            assertEquals("authorization_code", requestParams.get("grant_type"));
            assertEquals("test-authorization-code", requestParams.get("code"));
            assertEquals(redirectUri, requestParams.get("redirect_uri"));
            assertEquals(authorizationResult.codeVerifier(), requestParams.get("code_verifier"));

        } catch (ExecutionException | TimeoutException | IOException e) {
            throw new RuntimeException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    private URI getTokenEndpoint() {
        return URI.create("http://127.0.0.1:" + tokenServer.getAddress().getPort() + "/api/token");
    }

    private Map<String, String> parseQueryParams(String query) {
        Map<String, String> paramsMap = new HashMap<>();

        if (query == null || query.isBlank()) {
            return paramsMap;
        }

        String[] params = query.split("&");

        for (String param : params) {
            String[] entry = param.split("=", 2);

            if (entry.length == 2) {
                paramsMap.put(
                        URLDecoder.decode(entry[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(entry[1], StandardCharsets.UTF_8)
                );
            }
        }

        return paramsMap;
    }
}
