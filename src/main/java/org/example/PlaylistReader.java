package org.example;

import java.nio.file.Path;

public interface PlaylistReader {
    PlaylistImportResult readPlaylist(Path path);
}
