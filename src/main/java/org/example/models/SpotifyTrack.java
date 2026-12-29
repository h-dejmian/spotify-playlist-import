package org.example.models;

import java.net.URI;
import java.util.List;

public record SpotifyTrack(
        String id,
        String name,
        URI uri,
        List<SpotifyArtist> artists
        ) {
}
