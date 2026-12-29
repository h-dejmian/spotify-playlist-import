package org.example.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.Song;
import org.example.models.SpotifyTrack;
import org.example.models.SpotifyTrackSearchResponse;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

public class SpotifyTrackService {
    private static final int HTTP_RESPONSE_STATUS_OK = 200;
    private static final int TRACKS_LIMIT = 5;
    private static final String SPOTIFY_SEARCH_ENDPOINT = "https://api.spotify.com/v1/search";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI searchEndpoint;


    public SpotifyTrackService(HttpClient httpClient, ObjectMapper objectMapper) {
        this(httpClient, objectMapper, URI.create(SPOTIFY_SEARCH_ENDPOINT));
    }

    public SpotifyTrackService(HttpClient httpClient, ObjectMapper objectMapper, URI searchEndpoint) {
        this.httpClient = Objects.requireNonNull(httpClient);
        this.objectMapper = Objects.requireNonNull(objectMapper);
        this.searchEndpoint = Objects.requireNonNull(searchEndpoint);
    }

    public List<SpotifyTrack> searchTracks(Song song, String accessToken) {
        Objects.requireNonNull(accessToken);
        Objects.requireNonNull(song);

        if (accessToken.isBlank()) {
            throw new IllegalArgumentException("Access token nie może być pusty.");
        }

        String qParam = "track:" + song.title() + " artist:" + song.artist();

        String params = String.join("&",
                "q=" + encode(qParam),
                        "type=track",
                        "limit=" + TRACKS_LIMIT);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(searchEndpoint + "?" + params))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != HTTP_RESPONSE_STATUS_OK) {
                throw new RuntimeException("Błąd SpotifyAPI: " + response.statusCode() + "-" + response.body());
            }
            SpotifyTrackSearchResponse result = objectMapper.readValue(response.body(), SpotifyTrackSearchResponse.class);
            return result.tracks().items();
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
