package org.example;

import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {

    static void main() {
        Path path = Paths.get("songs.txt");
        PlaylistReader csvPlaylistReader = new CsvPlaylistReader();

        PlaylistImportResult playlistImportResult = csvPlaylistReader.readPlaylist(path);

        playlistImportResult.songs().forEach(System.out::println);

        System.out.println("Zakończono import.");
        System.out.println();
        System.out.println("Poprawnie odczytano " + playlistImportResult.songs().size() + " utworów.");
        System.out.println("Wystąpiło " + playlistImportResult.errors().size() + " błędów.");
        System.out.println("Lista błędów:");

        playlistImportResult.errors().forEach(System.out::println);
    }
}
