package org.example.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.AuthorizationResult;
import org.example.SpotifyTokenResponse;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public class SpotifyTokenService {
    private final HttpClient httpClient;
    private final String clientId;
    private final String redirectUri;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final URI tokenEndpoint;
    private static final int HTTP_RESPONSE_STATUS_OK = 200;

    public SpotifyTokenService(HttpClient httpClient, String clientId, String redirectUri) {
        this(httpClient, clientId, redirectUri,
                URI.create("https://accounts.spotify.com/api/token"));
    }

    public SpotifyTokenService(HttpClient httpClient, String clientId,
                               String redirectUri, URI tokenEndpoint) {
        this.httpClient = Objects.requireNonNull(httpClient);
        this.clientId = Objects.requireNonNull(clientId);
        this.redirectUri = Objects.requireNonNull(redirectUri);
        this.tokenEndpoint = Objects.requireNonNull(tokenEndpoint);
    }

    public SpotifyTokenResponse exchangeCodeForToken(AuthorizationResult authorizationResult) {
        Objects.requireNonNull(authorizationResult);
        String body = String.join("&",
                "client_id=" + encode(clientId),
                "grant_type=authorization_code",
                "code=" + encode(authorizationResult.authorizationCode()),
                "redirect_uri=" + encode(redirectUri),
                "code_verifier=" + encode(authorizationResult.codeVerifier())
                );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(tokenEndpoint)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != HTTP_RESPONSE_STATUS_OK) {
                throw new RuntimeException("Błąd SpotifyAPI: " + response.statusCode() + "-" + response.body());
            }
            return objectMapper.readValue(response.body(), SpotifyTokenResponse.class);
        }
        catch (JsonProcessingException e) {
            throw new RuntimeException("Problem podczas przetwarzania JSON.", e);
        }
        catch (IOException e) {
            throw new RuntimeException("Nie udało się skomunikować ze Spotify.", e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Oczekiwanie na odpowiedź Spotify zostało przerwane.", e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
