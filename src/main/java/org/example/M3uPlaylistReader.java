package org.example;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class M3uPlaylistReader implements PlaylistReader {
    private static final String EXT_INF = "#EXTINF";
    private final Validator validator = new Validator();

    @Override
    public PlaylistImportResult readPlaylist(Path path) {
        try {
            List<String> errorList = new ArrayList<>();
            List<Song> songPlaylist = new ArrayList<>();
            List<String> lines = Files.readAllLines(path);

            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);

                if (!line.startsWith(EXT_INF + ":")) {
                    continue;
                }

                List<String> lineErrors = validator.validateM3uLine(line);
                if (!lineErrors.isEmpty()) {
                    addErrors(i, lineErrors, errorList);
                    continue;
                }

                String[] lineComponents = line.substring(line.indexOf(",") + 1).split(" - ", 2);

                Song song = new Song(lineComponents[0].trim(), lineComponents[1].trim());

                List<String> songErrors = validator.validateSong(song);
                if (!songErrors.isEmpty()) {
                    addErrors(i, songErrors, errorList);
                    continue;
                }

                songPlaylist.add(song);
            }

            return new PlaylistImportResult(songPlaylist, errorList);
        } catch (IOException e) {
            throw new RuntimeException("Nie udało się odczytać pliku: " + path, e);
        }
    }

    private void addErrors(int lineNumber, List<String> errors, List<String> errorList) {
        for (String error : errors) {
            errorList.add("Linia " + (lineNumber + 1) + ": " + error);
        }
    }
}
