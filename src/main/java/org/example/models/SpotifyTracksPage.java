package org.example.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record SpotifyTracksPage(
        @JsonProperty("items") List<SpotifyTrack> items
) {
}
