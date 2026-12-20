package org.example.services;

import org.example.AuthorizationResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

public class SpotifyAuthServiceTest {
    private final int TEST_CALLBACK_PORT = 0;
    private final int CALLBACK_TIMEOUT = 5;
    private final int STATUS_CODE_CORRECT = 200;
    private final int STATUS_CODE_BAD_REQUEST = 400;
    private SpotifyAuthService spotifyAuthService;
    private CompletableFuture<URI> authorizationUriFuture;
    private ExecutorService executorService;

    @BeforeEach
    void setUp() {
        authorizationUriFuture = new CompletableFuture<>();
        spotifyAuthService = new SpotifyAuthService("test-client-id", TEST_CALLBACK_PORT, authorizationUriFuture::complete);

        executorService = Executors.newSingleThreadExecutor();
    }

    @AfterEach
    void tearDown() {
        executorService.shutdownNow();
    }

    @Test
    void shouldAuthorizeIfCorrectData() {
        Future<AuthorizationResult> resultFuture = executorService.submit(spotifyAuthService::authorize);
        try {
            URI authorizationUri = authorizationUriFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);

            Map<String, String> queryParams = parseQueryParams(authorizationUri.getRawQuery());

            String callbackUrl = queryParams.get("redirect_uri") + "?code=test-authorization-code&state=" + queryParams.get("state");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(callbackUrl))
                    .GET()
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

            assertEquals(STATUS_CODE_CORRECT, response.statusCode());

            AuthorizationResult authorizationResult = resultFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);
            assertEquals("test-authorization-code", authorizationResult.authorizationCode());
            assertEquals(64, authorizationResult.codeVerifier().length());
            assertEquals("test-client-id", queryParams.get("client_id"));
            assertEquals("code", queryParams.get("response_type"));
            assertEquals("S256", queryParams.get("code_challenge_method"));
            assertEquals("playlist-modify-private", queryParams.get("scope"));

            String codeVerifier = authorizationResult.codeVerifier();
            String codeChallenge = generateCodeChallenge(codeVerifier);

            assertEquals(codeChallenge, queryParams.get("code_challenge"));

        } catch (ExecutionException | TimeoutException | IOException e) {
            throw new RuntimeException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    @Test
    void shouldFailIfStateDoesNotMatch() {
        Future<AuthorizationResult> resultFuture = executorService.submit(spotifyAuthService::authorize);

        try {
            URI authorizationUri = authorizationUriFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);

            Map<String, String> queryParams = parseQueryParams(authorizationUri.getRawQuery());

            String callbackUrl = queryParams.get("redirect_uri") + "?code=test-authorization-code&state=incorrect-state";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(callbackUrl))
                    .GET()
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

            assertTrue(response.body().contains("Nieprawidłowy parametr stanu"));
            assertEquals(STATUS_CODE_BAD_REQUEST, response.statusCode());

            ExecutionException exception = assertThrows(ExecutionException.class, () -> resultFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS));
            assertInstanceOf(RuntimeException.class, exception.getCause());
            assertEquals("Nieprawidłowy parametr state.", exception.getCause().getMessage());

        } catch (ExecutionException | TimeoutException | IOException e) {
            throw new RuntimeException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    @Test
    void shouldFailIfSpotifyReturnsError() {
        Future<AuthorizationResult> resultFuture = executorService.submit(spotifyAuthService::authorize);

        try {
            URI authorizationUri = authorizationUriFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);

            Map<String, String> queryParams = parseQueryParams(authorizationUri.getRawQuery());

            String callbackUrl = queryParams.get("redirect_uri") + "?error=access_denied&state=" + queryParams.get("state");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(callbackUrl))
                    .GET()
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            assertTrue(response.body().contains("access_denied"));
            assertEquals(STATUS_CODE_BAD_REQUEST, response.statusCode());

            ExecutionException exception = assertThrows(ExecutionException.class, () -> resultFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS));
            assertInstanceOf(RuntimeException.class, exception.getCause());
            assertEquals("access_denied", exception.getCause().getMessage());
            assertEquals(
                    "Spotify odrzuciło autoryzację: access_denied",
                    response.body()
            );
        } catch (ExecutionException | TimeoutException | IOException e) {
            throw new RuntimeException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    @Test
    void shouldFailIfAuthorizationCodeIsMissing() {
        Future<AuthorizationResult> resultFuture = executorService.submit(spotifyAuthService::authorize);

        try {
            URI authorizationUri = authorizationUriFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS);

            Map<String, String> queryParams = parseQueryParams(authorizationUri.getRawQuery());

            String callbackUrl = queryParams.get("redirect_uri") + "?code=&state=" + queryParams.get("state");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(callbackUrl))
                    .GET()
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            assertTrue(response.body().contains("Nie otrzymano kodu autoryzacyjnego."));
            assertEquals(STATUS_CODE_BAD_REQUEST, response.statusCode());

            ExecutionException exception = assertThrows(ExecutionException.class, () -> resultFuture.get(CALLBACK_TIMEOUT, TimeUnit.SECONDS));
            assertInstanceOf(RuntimeException.class, exception.getCause());
            assertEquals("Nie otrzymano kodu autoryzacyjnego.", response.body());

        } catch (ExecutionException | TimeoutException | IOException e) {
            throw new RuntimeException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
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

    private String generateCodeChallenge(String codeVerifier) {
        try {
            byte[] codeVerBytes = codeVerifier.getBytes(StandardCharsets.US_ASCII);
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            byte[] digest = messageDigest.digest(codeVerBytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
