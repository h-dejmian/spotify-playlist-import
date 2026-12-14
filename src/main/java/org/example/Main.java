package org.example;

import org.example.services.SpotifyAuthService;
import org.example.services.SpotifyTokenService;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {

    static void main() {
        Path path = Paths.get("winamp_example.m3u8");
        String redirectUri = "http://127.0.0.1:8080/callback";
        PlaylistReader csvPlaylistReader = new CsvPlaylistReader();
        PlaylistReader m3U8PlaylistReader = new M3uPlaylistReader();

        String clientId = System.getenv("SPOTIFY_CLIENT_ID");

        SpotifyAuthService authService = new SpotifyAuthService(
                clientId,
                redirectUri
        );

        SpotifyTokenService tokenService = new SpotifyTokenService(HttpClient.newHttpClient(), clientId, redirectUri);

        AuthorizationResult authorizationResult = authService.authorize();
        SpotifyTokenResponse tokenResponse = tokenService.exchangeCodeForToken(authorizationResult);

        System.out.println("Token type: " + tokenResponse.tokenType());
        System.out.println("Scope: " + tokenResponse.scope());
        System.out.println("Expires in: " + tokenResponse.expiresIn());

//        PlaylistImportResult playlistImportResult = csvPlaylistReader.readPlaylist(path);
//        PlaylistImportResult playlistImportResult = m3U8PlaylistReader.readPlaylist(path);
//
//        playlistImportResult.songs().forEach(System.out::println);
//
//        System.out.println("Zakończono import.");
//        System.out.println();
//        System.out.println("Poprawnie odczytano " + playlistImportResult.songs().size() + " utworów.");
//        System.out.println("Wystąpiło " + playlistImportResult.errors().size() + " błędów.");
//        System.out.println("Lista błędów:");
//
//        playlistImportResult.errors().forEach(System.out::println);
    }
}
