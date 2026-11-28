package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

public class M3uPlaylistReaderTest {
    @TempDir
    Path tempDir;

    @Test
    void shouldReadSongsFromFile() throws IOException {
        Path file = tempDir.resolve("winamp_example.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:226,TEST_AUTHOR - TEST_SONG
                G:\\mp3\\music\\TEST_AUTHOR - TEST_SONG.mp3
                #EXTINF:223,TEST_AUTHOR2 - TEST_SONG2
                G:\\test.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();
        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(2, result.songs().size());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void shouldImportCorrectSongsAndCollectErrors() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:226,TEST_AUTHOR - TEST_SONG
                G:\\mp3\\music\\TEST_AUTHOR - TEST_SONG.mp3
                #EXTINF:223TEST_AUTHOR2 - TEST_SONG2
                G:\\test.mp3
                #EXTINF:223, - TEST_SONG3
                G:\\test2.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();

        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(1, result.songs().size());
        assertEquals(2, result.errors().size());

        assertEquals("TEST_AUTHOR", result.songs().getFirst().artist());
        assertEquals("TEST_SONG", result.songs().getFirst().title());
        assertEquals("Linia 4: Linia musi zawierać przecinek.", result.errors().getFirst());
        assertEquals("Linia 6: Artysta nie może być pusty.", result.errors().get(1));
    }

    @Test
    void shouldReturnErrorIfCommaMissing() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:223TEST_AUTHOR2 - TEST_SONG2
                G:\\test.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();

        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(1, result.errors().size());
        assertEquals("Linia 2: Linia musi zawierać przecinek.", result.errors().getFirst());
    }

    @Test
    void shouldReturnErrorIfIncorrectDescFormat() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:223,TEST_AUTHOR2TEST_SONG2
                G:\\test.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();

        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(1, result.errors().size());
        assertEquals("Linia 2: Nieprawidłowy format opisu utworu.", result.errors().getFirst());
    }

    @Test
    void shouldReturnErrorIfArtistEmpty() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:223,  - TEST_SONG2
                G:\\test.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();

        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(1, result.errors().size());
        assertEquals("Linia 2: Artysta nie może być pusty.", result.errors().getFirst());
    }

    @Test
    void shouldThrowRuntimeExceptionWhenFileDoesNotExist() {
        Path file = tempDir.resolve("songs.txt");

        M3uPlaylistReader reader = new M3uPlaylistReader();

        RuntimeException exception = assertThrows(
                RuntimeException.class, () -> reader.readPlaylist(file)
        );

        assertTrue(exception.getMessage().contains("Nie udało się odczytać pliku"));
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    void shouldParseArtistNameContainingHyphen() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:229,A-ha - Take on Me
                G:\\test.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();

        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(1, result.songs().size());
        assertEquals(0, result.errors().size());
        assertEquals("A-ha", result.songs().getFirst().artist());
        assertEquals("Take on Me", result.songs().getFirst().title());
    }

    @Test
    void shouldParseSongNameContainingHyphen() throws IOException {
        Path file = tempDir.resolve("songs.txt");

        Files.writeString(file, """
                #EXTM3U
                #EXTINF:229,Artist - Song - Live
                G:\\test.mp3
                """);

        M3uPlaylistReader m3uPlaylistReader = new M3uPlaylistReader();

        PlaylistImportResult result = m3uPlaylistReader.readPlaylist(file);

        assertEquals(1, result.songs().size());
        assertEquals(0, result.errors().size());
        assertEquals("Artist", result.songs().getFirst().artist());
        assertEquals("Song - Live", result.songs().getFirst().title());
    }
}
