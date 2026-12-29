package org.example.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record SpotifyTrackSearchResponse(
        @JsonProperty("tracks") SpotifyTracksPage tracks
) {
}
