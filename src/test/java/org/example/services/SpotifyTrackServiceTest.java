package org.example.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.example.Song;
import org.example.models.SpotifyArtist;
import org.example.models.SpotifyTrack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SpotifyTrackServiceTest {
    private SpotifyTrackService spotifyTrackService;
    private HttpServer server;
    private HttpClient httpClient;
    private String response;
    private String receivedRequestMethod;
    private String receivedRequestPath;
    private String receivedAuthorizationHeader;
    private String receivedRequestQuery;

    private ObjectMapper objectMapper;
    private int responseStatusCode;
    private static final int STATUS_CODE_CORRECT = 200;
    private static final int STATUS_CODE_UNAUTHORIZED = 401;

    @BeforeEach
    void setUp() throws IOException {
        responseStatusCode = STATUS_CODE_CORRECT;
        objectMapper = new ObjectMapper();
        httpClient = HttpClient.newHttpClient();
        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        response = """
                {
                          "tracks": {
                            "items": [
                              {
                                "id": "123",
                                "name": "Take On Me",
                                "uri": "spotify:track:123",
                                "artists": [
                                  {
                                    "id": "456",
                                    "name": "a-ha"
                                  }
                                ]
                              },
                              {
                                "id": "1234",
                                "name": "Du Hast",
                                "uri": "spotify:track:1234",
                                "artists": [
                                  {
                                    "id": "4567",
                                    "name": "rammstein"
                                  }
                                ]
                              }
                            ]
                          }
                        }
                """;

        server.createContext("/v1/search", exchange -> {
            receivedRequestMethod = exchange.getRequestMethod();
            receivedRequestPath = exchange.getRequestURI().getPath();
            receivedAuthorizationHeader = exchange.getRequestHeaders()
                    .getFirst("Authorization");
            receivedRequestQuery = exchange.getRequestURI().getRawQuery();

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatusCode, responseBytes.length);

            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(responseBytes);
            }
        });

        server.start();

        URI trackSearchEndpoint = URI.create(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/search"
        );

        spotifyTrackService = new SpotifyTrackService(httpClient, objectMapper, trackSearchEndpoint);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldReturnTracksIfCorrectInput() {
        Song song = new Song("A-ha", "Take on me");
        List<SpotifyTrack> result = spotifyTrackService.searchTracks(song, "test-access-token");

        assertEquals("GET", receivedRequestMethod);
        assertEquals("/v1/search", receivedRequestPath);
        assertEquals("Bearer test-access-token", receivedAuthorizationHeader);
        assertEquals(2, result.size());

        SpotifyTrack testTrack = result.getFirst();
        assertEquals("123", testTrack.id());
        assertEquals("Take On Me", testTrack.name());
        assertEquals(URI.create("spotify:track:123"), testTrack.uri());

        SpotifyTrack secondTrack = result.get(1);
        assertEquals("Du Hast", secondTrack.name());
        assertEquals("rammstein", secondTrack.artists().getFirst().name());

        SpotifyArtist spotifyArtist = testTrack.artists().getFirst();
        assertEquals("456", spotifyArtist.id());
        assertEquals("a-ha", spotifyArtist.name());

        assertTrue(receivedRequestQuery.contains("q=track%3ATake+on+me+artist%3AA-ha"));
        assertTrue(receivedRequestQuery.contains("type=track"));
        assertTrue(receivedRequestQuery.contains("limit=5"));
    }

    @Test
    void shouldThrowExceptionIfResponseStatusIsNot200() {
        responseStatusCode = STATUS_CODE_UNAUTHORIZED;
        Song song = new Song("A-ha", "Take on me");

        RuntimeException exception = assertThrows(RuntimeException.class, () -> spotifyTrackService.searchTracks(song, "test-access-token"));
        assertTrue(exception.getMessage().contains("401"));
    }

    @Test
    void shouldThrowExceptionIfConnectionFails() {
        server.stop(0);
        Song song = new Song("A-ha", "Take on me");

        RuntimeException exception = assertThrows(RuntimeException.class, () -> spotifyTrackService.searchTracks(song, "test-access-token"));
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
        Song song = new Song("A-ha", "Take on me");

        RuntimeException exception = assertThrows(RuntimeException.class, () -> spotifyTrackService.searchTracks(song, "test-access-token"));
        assertTrue(exception.getMessage().contains("Problem podczas przetwarzania JSON."));
        assertInstanceOf(JsonProcessingException.class, exception.getCause());
    }
}
