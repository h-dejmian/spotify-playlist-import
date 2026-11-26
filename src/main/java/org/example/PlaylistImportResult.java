package org.example;

import java.util.List;

public record PlaylistImportResult(
        List<Song> songs,
        List<String> errors
) {
    public PlaylistImportResult {
        songs = List.copyOf(songs);
        errors = List.copyOf(errors);
    }
}
