package org.example.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.SpotifyUser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Objects;

public class SpotifyUserService {
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final URI userEndpoint;
    private static final int HTTP_RESPONSE_STATUS_OK = 200;

    public SpotifyUserService(HttpClient httpClient) {
        this(httpClient, URI.create("https://api.spotify.com/v1/me"));
    }

    public SpotifyUserService(HttpClient httpClient, URI userEndpoint) {
        this.httpClient = Objects.requireNonNull(httpClient);
        this.userEndpoint = Objects.requireNonNull(userEndpoint);
    }

    public SpotifyUser getCurrentUser(String accessToken) {
        Objects.requireNonNull(accessToken);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(userEndpoint)
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != HTTP_RESPONSE_STATUS_OK) {
                throw new RuntimeException("Błąd SpotifyAPI: " + response.statusCode() + "-" + response.body());
            }
            return objectMapper.readValue(response.body(), SpotifyUser.class);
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
}
