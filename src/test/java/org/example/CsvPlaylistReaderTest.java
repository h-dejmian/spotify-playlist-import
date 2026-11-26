package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class CsvPlaylistReaderTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReadSongsFromFile() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                Metallica;Nothing Else Matters
                Queen;Bohemian Rhapsody
                """);

        CsvPlaylistReader csvPlaylistReader = new CsvPlaylistReader();
        PlaylistImportResult result = csvPlaylistReader.readPlaylist(file);

        assertEquals(2, result.songs().size());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void shouldImportCorrectSongsAndCollectErrors() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                Metallica;Nothing Else Matters
                Queen
                ;Bohemian Rhapsody
                """);

        CsvPlaylistReader reader = new CsvPlaylistReader();

        PlaylistImportResult result = reader.readPlaylist(file);

        assertEquals(1, result.songs().size());
        assertEquals(2, result.errors().size());

        assertEquals("Metallica", result.songs().getFirst().artist());
        assertEquals("Nothing Else Matters", result.songs().getFirst().title());
        assertEquals("Linia 2: Nieprawidłowa liczba kolumn.", result.errors().getFirst());
        assertEquals("Linia 3: Artysta nie może być pusty.", result.errors().get(1));
    }

    @Test
    void shouldThrowRuntimeExceptionWhenFileDoesNotExist() {
        Path file = tempDir.resolve("songs.txt");

        CsvPlaylistReader reader = new CsvPlaylistReader();

        RuntimeException exception = assertThrows(
                RuntimeException.class, () -> reader.readPlaylist(file)
        );

        assertTrue(exception.getMessage().contains("Nie udało się odczytać pliku"));
        assertInstanceOf(IOException.class, exception.getCause());
    }
}
